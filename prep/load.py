"""2단계: 검수된 JSON -> 운영 DB 직접 insert + SQL 파일 export.

사용법:
    python load.py data/extracted/extracted_20260821_120000.json --project-id 1

옵션:
    --project-id N       (필수) 메뉴를 적재할 프로젝트 ID (project 테이블의 project_id)
    --force              needs_review=true 인 항목도 강제로 적재 (기본은 건너뜀)
    --sql-out PATH        export할 SQL 파일 경로 (기본: data/exported_<타임스탬프>.sql)

동작:
    1. JSON에 있는 메뉴들을 순서대로 운영 DB(config의 DB_* 값)에 직접 INSERT
       - (project_id, day) 는 UNIQUE -> 같은 프로젝트에 이미 존재하는 day면 건너뜀 (덮어쓰지 않음)
         (다른 프로젝트에 같은 day가 있어도 상관없음)
       - menu_id 는 DB가 자동 채번 (프로젝트가 여러 개라 day를 menu_id로 쓸 수 없음)
       - Ingredient 는 이름 기준으로 dedupe (이미 있으면 재사용, 없으면 새로 insert)
       - Menu_Ingredient 는 (menu_id, ingredient_id) UNIQUE 라고 가정 -> INSERT IGNORE
    2. 동시에 실제 실행한 것과 동일한 INSERT문을 SQL 파일로도 저장
       -> 이 파일을 자바 프로젝트의 resources/data.sql 로 복사해서 쓰면 됨 (dev 프로파일 전용)
"""
from __future__ import annotations

import argparse
import json
from datetime import datetime

import pymysql
import requests

import config


# 화질 좋은 순서대로 시도. 쇼츠(세로 영상)는 maxresdefault가 원본 해상도(세로)로
# 나오는 경우가 많아서 9:16 박스에 거의 그대로 맞고, 화질도 제일 좋다. 못 구하면
# 점점 낮은 해상도로 내려가면서 재시도.
THUMBNAIL_CANDIDATES = ["maxresdefault.jpg", "sddefault.jpg", "hqdefault.jpg"]

# 유튜브 CDN은 요청한 해상도가 실제로 없어도 200 OK와 함께 작은 회색 placeholder
# 이미지를 내려준다(고정된 크기의 더미 이미지). 진짜 썸네일은 보통 수십 KB인데
# placeholder는 이보다 훨씬 작으므로, 이 바이트 수보다 작으면 "이 해상도는 없다"로
# 보고 다음 후보로 넘어간다.
MIN_THUMBNAIL_BYTES = 2000


def download_thumbnail(video_id: str, project_id: int) -> None:
    """유튜브 CDN에서 썸네일을 내려받아 docker/thumbnails/{project_id}/{video_id}.jpg로 저장한다.

    이미 파일이 있으면 건너뛴다(재실행해도 중복 다운로드 안 함). 실패해도(영상이
    비공개로 바뀌었거나 네트워크 문제 등) 메뉴 적재 자체를 막을 정도는 아니라서,
    경고만 출력하고 계속 진행한다 — 프론트는 썸네일이 없으면 이미지가 안 뜨는 정도로
    그친다.
    """
    if not video_id:
        return

    dest_dir = config.THUMBNAILS_DIR / str(project_id)
    dest = dest_dir / f"{video_id}.jpg"
    if dest.exists():
        return
    dest_dir.mkdir(parents=True, exist_ok=True)

    for filename in THUMBNAIL_CANDIDATES:
        url = f"https://img.youtube.com/vi/{video_id}/{filename}"
        try:
            resp = requests.get(url, timeout=10)
            resp.raise_for_status()
        except Exception:  # noqa: BLE001 - 이 해상도만 실패한 거니 다음 후보로
            continue

        if len(resp.content) < MIN_THUMBNAIL_BYTES:
            continue  # placeholder로 판단, 다음 후보로

        dest.write_bytes(resp.content)
        return

    print(f"  ⚠ 썸네일 다운로드 실패 (video_id={video_id}): 사용 가능한 해상도를 찾지 못함")


def get_connection():
    conn = pymysql.connect(
        host=config.DB_HOST,
        port=config.DB_PORT,
        user=config.DB_USER,
        password=config.DB_PASSWORD,
        database=config.DB_NAME,
        charset="utf8mb4",
        autocommit=False,
    )
    return conn


def load_ingredient_cache(cursor) -> dict[str, int]:
    cursor.execute("SELECT ingredient_id, name FROM ingredient")
    return {name: ingredient_id for ingredient_id, name in cursor.fetchall()}


def main() -> None:
    parser = argparse.ArgumentParser(description="검수된 JSON을 DB에 적재하고 SQL로도 export")
    parser.add_argument("--project-id", type=int, required=True,
                        help="적재할 프로젝트 ID (예: 1=10만원으로 한 달 살기, 2=30만원으로 두 달 살기)")
    parser.add_argument("json_path", help="extract.py가 만든(그리고 검수한) JSON 파일 경로")
    parser.add_argument("--force", action="store_true", help="needs_review=true 항목도 적재")
    parser.add_argument("--sql-out", default=None, help="export할 SQL 파일 경로")
    args = parser.parse_args()

    with open(args.json_path, encoding="utf-8") as f:
        records = json.load(f)

    timestamp = datetime.now().strftime("%Y%m%d_%H%M%S")
    sql_out = args.sql_out or str(config.DATA_DIR / f"exported_{timestamp}.sql")

    sql_statements: list[str] = []
    skipped: list[str] = []
    inserted_menus = 0
    inserted_ingredients = 0
    inserted_links = 0

    conn = get_connection()
    try:
        with conn.cursor() as cursor:
            cursor.execute("SELECT name FROM project WHERE project_id = %s", (args.project_id,))
            project_row = cursor.fetchone()
            if project_row is None:
                raise SystemExit(f"project_id={args.project_id} 가 project 테이블에 없습니다.")
            print(f"대상 프로젝트: {args.project_id} ({project_row[0]})")

            ingredient_cache = load_ingredient_cache(cursor)

            for record in records:
                title = record.get("video_title", record.get("video_id", "?"))

                if record.get("needs_review") and not args.force:
                    print(f"건너뜀 (검수 필요 표시됨): {title}")
                    skipped.append(title)
                    continue

                day = record.get("day")
                cursor.execute(
                    "SELECT menu_id FROM menu WHERE project_id = %s AND day = %s",
                    (args.project_id, day),
                )
                existing = cursor.fetchone()
                if existing:
                    print(f"건너뜀 (프로젝트 {args.project_id}에 이미 존재하는 day={day}): {title}")
                    skipped.append(title)
                    continue

                menu_sql = (
                    "INSERT INTO menu (project_id, day, name, recipe, video_id) "
                    "VALUES (%s, %s, %s, %s, %s)"
                )
                menu_params = (
                    args.project_id,
                    day,
                    record.get("menu_name", ""),
                    record.get("recipe", ""),
                    record.get("video_id", ""),
                )
                cursor.execute(menu_sql, menu_params)
                menu_id = cursor.lastrowid
                # export하는 SQL에는 실제로 채번된 menu_id를 넣어서, 같은 순서로 실행하면
                # 아래 menu_ingredient가 같은 menu_id에 연결되도록 한다.
                export_menu_sql = (
                    "INSERT INTO menu (menu_id, project_id, day, name, recipe, video_id) "
                    "VALUES (%s, %s, %s, %s, %s, %s)"
                )
                sql_statements.append(
                    cursor.mogrify(export_menu_sql, (menu_id, *menu_params)) + ";"
                )
                inserted_menus += 1
                download_thumbnail(record.get("video_id", ""), args.project_id)

                for ing in record.get("ingredients", []):
                    name = (ing.get("name") or "").strip()
                    if not name:
                        continue

                    ingredient_id = ingredient_cache.get(name)
                    if ingredient_id is None:
                        ing_sql = "INSERT INTO ingredient (name, type) VALUES (%s, %s)"
                        ing_params = (name, ing.get("type", "기타"))
                        cursor.execute(ing_sql, ing_params)
                        ingredient_id = cursor.lastrowid
                        ingredient_cache[name] = ingredient_id
                        sql_statements.append(cursor.mogrify(ing_sql, ing_params) + ";")
                        inserted_ingredients += 1

                    link_sql = (
                        "INSERT IGNORE INTO menu_ingredient "
                        "(menu_id, ingredient_id, amount_type, amount_value, amount_unit, amount_text) "
                        "VALUES (%s, %s, %s, %s, %s, %s)"
                    )
                    link_params = (
                        menu_id,
                        ingredient_id,
                        ing.get("amount_type", "APPROX"),
                        ing.get("amount_value"),
                        ing.get("amount_unit"),
                        ing.get("amount_text"),
                    )
                    cursor.execute(link_sql, link_params)
                    sql_statements.append(cursor.mogrify(link_sql, link_params) + ";")
                    inserted_links += 1

                print(f"적재 완료: day={day} {title}")

        conn.commit()
    except Exception:
        conn.rollback()
        raise
    finally:
        conn.close()

    with open(sql_out, "w", encoding="utf-8") as f:
        f.write("\n".join(sql_statements) + "\n")

    print()
    print(f"운영 DB 적재: menu {inserted_menus}건 / ingredient(신규) {inserted_ingredients}건 / menu_ingredient {inserted_links}건")
    print(f"SQL export: {sql_out}")
    if skipped:
        print(f"건너뛴 항목 {len(skipped)}개: {skipped}")
    print()
    print(f"-> {sql_out} 내용을 자바 프로젝트의 src/main/resources/data.sql 로 복사하면 dev 프로파일에서 자동 로드됩니다.")


if __name__ == "__main__":
    main()
