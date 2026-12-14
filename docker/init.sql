-- 컨테이너를 처음 띄울 때(볼륨이 비어있을 때) 딱 한 번만 실행됨.
-- dev용 / 운영(prod)용 DB를 분리해서, dev 프로파일의 ddl-auto=create-drop이
-- 운영(msps_prod) 데이터를 건드리지 않도록 한다.
--
-- 테이블 스키마는 이 파일(SQL)이 기준이다. back의 JPA 엔티티는 이 구조에 맞춰서 작성한다.
-- prod는 ddl-auto=validate라서 Hibernate가 테이블을 새로 만들어주지 않으므로, msps_prod의
-- 테이블은 반드시 여기서 미리 만들어둬야 한다. msps_dev는 어차피 dev 프로파일의
-- ddl-auto=create-drop이 앱 켤 때마다 새로 만들지만, 여기서도 동일하게 만들어서 back 없이도
-- 바로 테스트할 수 있게 해둔다.

CREATE DATABASE IF NOT EXISTS msps_dev  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS msps_prod CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- 프로시저는 임시로 만들어서 끝에 DROP할 거라, 어디 만들든 상관없지만
-- CREATE PROCEDURE는 현재 선택된 DB가 있어야 하므로 하나를 선택해둔다.
USE msps_prod;

DELIMITER $$

CREATE PROCEDURE msps_create_schema(IN target_db VARCHAR(64))
BEGIN
    -- 프로젝트(유튜브 재생목록) 목록. menu, users가 project_id로 참조하므로 가장 먼저 만든다.
    SET @create_project = CONCAT('CREATE TABLE IF NOT EXISTS `', target_db, '`.`project` (
        `project_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
        `name` VARCHAR(255) NOT NULL
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4');
    PREPARE stmt FROM @create_project; EXECUTE stmt; DEALLOCATE PREPARE stmt;

    SET @create_menu = CONCAT('CREATE TABLE IF NOT EXISTS `', target_db, '`.`menu` (
        `menu_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
        `project_id` BIGINT NOT NULL,
        `day` INT NOT NULL,
        `name` VARCHAR(255),
        `recipe` TEXT,
        `video_id` VARCHAR(20) NOT NULL,
        UNIQUE KEY `uk_menu_project_day` (`project_id`, `day`),
        CONSTRAINT `fk_menu_project` FOREIGN KEY (`project_id`) REFERENCES `', target_db, '`.`project` (`project_id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4');
    PREPARE stmt FROM @create_menu; EXECUTE stmt; DEALLOCATE PREPARE stmt;

    -- 'user'는 MySQL 예약어라 테이블명을 'users'로 함
    SET @create_users = CONCAT('CREATE TABLE IF NOT EXISTS `', target_db, '`.`users` (
        `user_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
        `name` VARCHAR(255),
        `email` VARCHAR(255) NOT NULL,
        `provider` VARCHAR(50) NOT NULL,
        `provider_id` VARCHAR(255) NOT NULL,
        `nickname_set` BOOLEAN NOT NULL DEFAULT FALSE,
        `project_id` BIGINT NULL,
        `last_seen_version` VARCHAR(20) NULL,
        `created_at` DATETIME(6) NULL,
        `updated_at` DATETIME(6) NULL,
        `deleted_at` DATETIME(6) NULL,
        UNIQUE KEY `uk_users_provider_id` (`provider`, `provider_id`),
        CONSTRAINT `fk_users_project` FOREIGN KEY (`project_id`) REFERENCES `', target_db, '`.`project` (`project_id`)
            ON DELETE SET NULL
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4');
    PREPARE stmt FROM @create_users; EXECUTE stmt; DEALLOCATE PREPARE stmt;

    -- 즐겨찾기: 행이 존재하면 즐겨찾기한 것, 없으면 아닌 것 (boolean 컬럼 대신 존재 여부로 표현)
    -- 취소는 하드 삭제라서 TimeBaseEntity(소프트 삭제) 안 쓰고 created_at만 둠
    SET @create_favorite = CONCAT('CREATE TABLE IF NOT EXISTS `', target_db, '`.`favorite` (
        `favorite_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
        `user_id` BIGINT NOT NULL,
        `menu_id` BIGINT NOT NULL,
        `created_at` DATETIME(6) NULL,
        UNIQUE KEY `uk_favorite_user_menu` (`user_id`, `menu_id`),
        CONSTRAINT `fk_fav_user` FOREIGN KEY (`user_id`) REFERENCES `', target_db, '`.`users` (`user_id`)
            ON DELETE CASCADE,
        CONSTRAINT `fk_fav_menu` FOREIGN KEY (`menu_id`) REFERENCES `', target_db, '`.`menu` (`menu_id`)
            ON DELETE CASCADE
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4');
    PREPARE stmt FROM @create_favorite; EXECUTE stmt; DEALLOCATE PREPARE stmt;

    -- "만들어봤어요" 체크: 사람마다 따로 기록
    SET @create_checks = CONCAT('CREATE TABLE IF NOT EXISTS `', target_db, '`.`checks` (
        `checks_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
        `user_id` BIGINT NOT NULL,
        `menu_id` BIGINT NOT NULL,
        `created_at` DATETIME(6) NULL,
        UNIQUE KEY `uk_checked_user_menu` (`user_id`, `menu_id`),
        CONSTRAINT `fk_chk_user` FOREIGN KEY (`user_id`) REFERENCES `', target_db, '`.`users` (`user_id`)
            ON DELETE CASCADE,
        CONSTRAINT `fk_chk_menu` FOREIGN KEY (`menu_id`) REFERENCES `', target_db, '`.`menu` (`menu_id`)
            ON DELETE CASCADE
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4');
    PREPARE stmt FROM @create_checks; EXECUTE stmt; DEALLOCATE PREPARE stmt;

    SET @create_ingredient = CONCAT('CREATE TABLE IF NOT EXISTS `', target_db, '`.`ingredient` (
        `ingredient_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
        `name` VARCHAR(255) NOT NULL,
        `type` VARCHAR(255),
        UNIQUE KEY `uk_ingredient_name` (`name`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4');
    PREPARE stmt FROM @create_ingredient; EXECUTE stmt; DEALLOCATE PREPARE stmt;

        -- 코멘트: 1인 1메뉴 1개 (user_id + menu_id 유니크), 수정은 덮어쓰기, 삭제는 하드 삭제
    SET @create_comment = CONCAT('CREATE TABLE IF NOT EXISTS `', target_db, '`.`comment` (
        `comment_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
        `user_id` BIGINT NOT NULL,
        `menu_id` BIGINT NOT NULL,
        `content` VARCHAR(500),
        UNIQUE KEY `uk_comment_menu_user` (`menu_id`, `user_id`),
        CONSTRAINT `fk_cmt_user` FOREIGN KEY (`user_id`) REFERENCES `', target_db, '`.`users` (`user_id`)
            ON DELETE CASCADE,
        CONSTRAINT `fk_cmt_menu` FOREIGN KEY (`menu_id`) REFERENCES `', target_db, '`.`menu` (`menu_id`)
            ON DELETE CASCADE
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4');
    PREPARE stmt FROM @create_comment; EXECUTE stmt; DEALLOCATE PREPARE stmt;

    SET @create_menu_ingredient = CONCAT('CREATE TABLE IF NOT EXISTS `', target_db, '`.`menu_ingredient` (
        `menu_ingredient_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
        `menu_id` BIGINT NOT NULL,
        `ingredient_id` BIGINT NOT NULL,
        `amount_type` ENUM(''EXACT'', ''APPROX'') NOT NULL,
        `amount_value` DOUBLE NULL,
        `amount_unit` VARCHAR(20) NULL,
        `amount_text` VARCHAR(255) NULL,
        UNIQUE KEY `uk_menu_ingredient` (`menu_id`, `ingredient_id`),
        CONSTRAINT `fk_mi_menu` FOREIGN KEY (`menu_id`) REFERENCES `', target_db, '`.`menu` (`menu_id`)
            ON DELETE CASCADE,
        CONSTRAINT `fk_mi_ingredient` FOREIGN KEY (`ingredient_id`) REFERENCES `', target_db, '`.`ingredient` (`ingredient_id`)
            ON DELETE CASCADE
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4');
    PREPARE stmt FROM @create_menu_ingredient; EXECUTE stmt; DEALLOCATE PREPARE stmt;
END$$

DELIMITER ;

CALL msps_create_schema('msps_dev');
CALL msps_create_schema('msps_prod');

-- 프로젝트 시드. 이름은 클라이언트 인코딩에 영향받지 않도록 16진수(UTF-8)로 넣고, 뜻은 주석으로 남긴다.
--   1: 10만원으로 한 달 살기 / 2: 30만원으로 두 달 살기(기존 프로젝트) / 3: 100만원으로 100일 살기
INSERT IGNORE INTO msps_dev.project (project_id, name) VALUES
    (1, CONVERT(0x3130EBA78CEC9B90EC9CBCEBA19C20ED959C20EB8BAC20EC82B4EAB8B0 USING utf8mb4)),
    (2, CONVERT(0x3330EBA78CEC9B90EC9CBCEBA19C20EB919020EB8BAC20EC82B4EAB8B0 USING utf8mb4)),
    (3, CONVERT(0x313030EBA78CEC9B90EC9CBCEBA19C20313030EC9DBC20EC82B4EAB8B0 USING utf8mb4));
INSERT IGNORE INTO msps_prod.project (project_id, name) VALUES
    (1, CONVERT(0x3130EBA78CEC9B90EC9CBCEBA19C20ED959C20EB8BAC20EC82B4EAB8B0 USING utf8mb4)),
    (2, CONVERT(0x3330EBA78CEC9B90EC9CBCEBA19C20EB919020EB8BAC20EC82B4EAB8B0 USING utf8mb4)),
    (3, CONVERT(0x313030EBA78CEC9B90EC9CBCEBA19C20313030EC9DBC20EC82B4EAB8B0 USING utf8mb4));

DROP PROCEDURE msps_create_schema;
