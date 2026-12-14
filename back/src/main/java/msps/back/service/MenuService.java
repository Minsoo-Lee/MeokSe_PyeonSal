package msps.back.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import msps.back.dto.response.AllMenuIngredientsGetResponse;
import msps.back.dto.response.DailyDetailGetResponse;
import msps.back.dto.response.DailyGetResponse;
import msps.back.dto.response.FavoritesGetResponse;
import msps.back.entity.*;
import msps.back.entity.type.AmountType;
import msps.back.repository.*;
import org.jspecify.annotations.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class MenuService {

    private static final int PAGE_SIZE = 8;

    private final MenuRepository menuRepository;
    private final MenuIngredientRepository menuIngredientRepository;
    private final CheckRepository checkRepository;
    private final FavoriteRepository favoriteRepository;
    private final UserRepository userRepository;
    private final CommentRepository commentRepository;
    private final ProjectRepository projectRepository;

    public DailyGetResponse getMenuInfos(int page, int limit, Long userId, Long projectId) {
        Pageable pageable = PageRequest.of(page - 1, limit);
//         Page<Menu> menuPage = menuRepository.findAllByOrderByDayAsc(pageable);
        Page<Menu> menuPage = menuRepository.findAllByProject_IdOrderByDayAsc(projectId, pageable);

        List<Menu> menus = menuPage.getContent();
        List<Long> menuIds = menus.stream().map(Menu::getId).toList();
        List<MenuIngredient> ingredients =
                menuIngredientRepository.findByMenuIdsWithIngredient(menuIds);

        Map<Long, List<String>> ingredientNamesByMenuId = getIngredientNamesByMenuId(ingredients);

        Set<Long> checks = new HashSet<>(checkRepository.findMenuIdsByUserIdAndMenuIdIn(userId, menuIds));
        Set<Long> favorites = new HashSet<>(
                favoriteRepository.
                        findMenuIdsByUserIdAndMenuIdIn(userId, menuIds));
        Map<Long, String> comments = this.getCommentsById(userId, menuIds);

        List<DailyGetResponse.MenuInfo> menuInfos = menus.stream()
                .map(menu -> new DailyGetResponse.MenuInfo(
                        menu.getId(),
                        menu.getDay(),
                        menu.getName(),
                        ingredientNamesByMenuId.getOrDefault(menu.getId(), List.of()),
                        checks.contains(menu.getId()),
                        favorites.contains(menu.getId()),
                        comments.get(menu.getId())
                ))
                .toList();

        return new DailyGetResponse(menuInfos, (int) menuPage.getTotalElements());
    }

    private static final List<String> TYPE_ORDER = List.of("육류", "해산물", "채소", "곡류", "기타", "양념");

    private static int typeRank(String type) {
        int idx = TYPE_ORDER.indexOf(type);
        return idx == -1 ? TYPE_ORDER.size() : idx;
    }

    private static @NonNull Map<Long, List<String>> getIngredientNamesByMenuId(List<MenuIngredient> ingredients) {
        // menu_id별로 묶고, 양념 제외하고, 상세 페이지와 같은 순서(종류 순 → 이름 가나다순)로 이름만 뽑기
        return ingredients.stream()
                .filter(mi -> !"양념".equals(mi.getIngredient().getType()))
                .sorted(Comparator
                        .comparingInt((MenuIngredient mi) -> typeRank(mi.getIngredient().getType()))
                        .thenComparing(mi -> mi.getIngredient().getName()))
                .collect(Collectors.groupingBy(
                        mi -> mi.getMenu().getId(),
                        Collectors.mapping(mi -> mi.getIngredient().getName(), Collectors.toList())
                ));
    }

    public DailyDetailGetResponse getMenuDetail(Long userId, Long menuId, Long projectId) {
        // IngredientInfo 구하기
        List<MenuIngredient> menuIngredients =
                menuIngredientRepository.findMenuIngredientsByMenuId(menuId);

        List<DailyDetailGetResponse.IngredientInfo> ingredientInfos =
                menuIngredients.stream()
                        .map(mi -> new DailyDetailGetResponse.IngredientInfo(
                                mi.getIngredient().getName(),
                                mi.getIngredient().getType(),
                                mi.getAmountType() == AmountType.APPROX ?
                                        mi.getAmountText() :
                                        formatAmountValue(mi.getAmountValue()) + " " + mi.getAmountUnit()
                        )).toList();

        // page 구하기
        Menu menu = menuRepository.findById(menuId).orElseThrow(RuntimeException::new);
        // int count = menuRepository.countByDayLessThan(menu.getDay());
        int count = menuRepository.countByProject_IdAndDayLessThan(projectId, menu.getDay());
        int page = (count / PAGE_SIZE) + 1;

        // 이전/다음 메뉴 (day 기준. 0일차 준비 레시피도 순환에 포함)
//        Menu prevMenu = menuRepository.findFirstByDayLessThanOrderByDayDesc(menu.getDay()).orElse(null);
        Menu prevMenu = menuRepository.
                findFirstByProject_IdAndDayLessThanOrderByDayDesc(projectId, menu.getDay()).orElse(null);
//        Menu nextMenu = menuRepository.findFirstByDayGreaterThanOrderByDayAsc(menu.getDay()).orElse(null);
        Menu nextMenu = menuRepository.
                findFirstByProject_IdAndDayGreaterThanOrderByDayAsc(projectId, menu.getDay()).orElse(null);

        Long prevMenuId = prevMenu != null ? prevMenu.getId() : null;
        Integer prevDay = prevMenu != null ? prevMenu.getDay() : null;
        String prevName = prevMenu != null ? prevMenu.getName() : null;
        Long nextMenuId = nextMenu != null ? nextMenu.getId() : null;
        Integer nextDay = nextMenu != null ? nextMenu.getDay() : null;
        String nextName = nextMenu != null ? nextMenu.getName() : null;

        // favorite, check 상태 구하기
        boolean checked = checkRepository.findByUserIdAndMenuId(userId, menuId).isPresent();
        boolean favorite = favoriteRepository.findByUserIdAndMenuId(userId, menuId).isPresent();

        return new DailyDetailGetResponse(
                menu.getName(),
                menu.getDay(),
                menu.getRecipe(),
                page,
                menu.getVideoId(),
                checked,
                favorite,
                ingredientInfos,
                prevMenuId,
                prevDay,
                prevName,
                nextMenuId,
                nextDay,
                nextName);
    }

    private String formatAmountValue(double value) {
        return value == Math.floor(value)
                ? String.valueOf((long) value)
                : String.valueOf(value);
    }

    public List<AllMenuIngredientsGetResponse> getAllData(Long userId, Long projectId) {
        List<MenuIngredient> allMI = menuIngredientRepository.findAllWithMenuAndIngredient(projectId);

        List<Long> menuIds = allMI.stream()
                .map(mi -> mi.getMenu().getId())
                .distinct()
                .toList();

        Set<Long> checkedMenuIds =
                new HashSet<>(checkRepository.findMenuIdsByUserIdAndMenuIdIn(userId, menuIds));

        Map<Long, AllMenuIngredientsGetResponse> allMap = new HashMap<>();

        for (MenuIngredient mi : allMI) {
            Long menuId = mi.getMenu().getId();
            if (!allMap.containsKey(menuId)) {
                AllMenuIngredientsGetResponse dto =
                        new AllMenuIngredientsGetResponse(
                                menuId,
                                mi.getMenu().getDay(),
                                mi.getMenu().getName(),
                                checkedMenuIds.contains(menuId)
                                );
                allMap.put(menuId, dto);
            }
            AllMenuIngredientsGetResponse response = allMap.get(mi.getMenu().getId());

            // 만능양념장(0일차, menu_id=0)에 한해서는 양념도 포함해 재료를 전부 보여준다.
            if (mi.getMenu().getId() == 0) {
                response.addIngredientInfo(getInfo(mi));
            }
            else {
                if (!mi.getIngredient().getType().equals("양념")) {
                    response.addIngredientInfo(
                            getInfo(mi)
                    );
                }
            }
        }
        return allMap.values().stream().toList();
    }

    private static AllMenuIngredientsGetResponse.@NonNull IngredientInfo getInfo(MenuIngredient mi) {
        return new AllMenuIngredientsGetResponse.IngredientInfo(
                mi.getIngredient().getId(),
                mi.getIngredient().getName(),
                mi.getIngredient().getType(),
                mi.getAmountType(),
                mi.getAmountValue(),
                mi.getAmountUnit(),
                mi.getAmountText()
        );
    }

    public boolean addCheck(Long menuId, Long userId, Long projectId) {
        try {
            Optional<Check> existing = checkRepository.findByUserIdAndMenuId(userId, menuId);
            if (existing.isPresent()) {
                checkRepository.delete(existing.get());
                return false;
            }
            Check check = Check.builder()
                    .menu(menuRepository.getReferenceById(menuId))
                    .user(userRepository.getReferenceById(userId))
                    .build();
            checkRepository.save(check);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public boolean addFavorite(Long menuId, Long userId, Long projectId) {
        try {
            Optional<Favorite> existing = favoriteRepository.findByUserIdAndMenuId(userId, menuId);
            if (existing.isPresent()) {
                favoriteRepository.delete(existing.get());
                return false;
            }
            Favorite favorite = Favorite.builder()
                    .menu(menuRepository.getReferenceById(menuId))
                    .user(userRepository.getReferenceById(userId))
                    .build();
            favoriteRepository.save(favorite);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public FavoritesGetResponse getFavoriteMenuInfos(int page, int limit, Long userId, Long projectId) {
        Pageable pageable = PageRequest.of(page - 1, limit);
        Page<Menu> menuPage = favoriteRepository.findFavoriteMenusByUserIdAndProjectId(userId, projectId, pageable);

        List<Menu> menus = menuPage.getContent();
        List<Long> menuIds = menus.stream().map(Menu::getId).toList();
        List<MenuIngredient> ingredients =
                menuIngredientRepository.findByMenuIdsWithIngredient(menuIds);

        Map<Long, List<String>> ingredientNamesByMenuId = getIngredientNamesByMenuId(ingredients);

        Map<Long, String> comments = this.getCommentsById(userId, menuIds);

        List<FavoritesGetResponse.MenuInfo> menuInfos = menus.stream()
                .map(menu -> new FavoritesGetResponse.MenuInfo(
                        menu.getId(),
                        menu.getDay(),
                        menu.getName(),
                        ingredientNamesByMenuId.getOrDefault(menu.getId(), List.of()),
                        true,
                        comments.get(menu.getId())
                ))
                .toList();

        return new FavoritesGetResponse(menuInfos, (int) menuPage.getTotalElements());
    }

    private Map<Long, String> getCommentsById(Long userId, List<Long> menuIds) {
        return commentRepository.findByUserIdAndMenuIdIn(userId, menuIds).stream()
                .collect(Collectors.toMap(c -> c.getMenu().getId(), Comment::getContent));
    }
}
