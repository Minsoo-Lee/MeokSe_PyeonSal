package msps.back.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import msps.back.dto.request.CommentSaveRequest;
import msps.back.dto.response.*;
import msps.back.entity.User;
import msps.back.service.CommentService;
import msps.back.service.MenuService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/menu")
public class MenuController {

    private final MenuService menuService;
    private final CommentService commentService;

    @GetMapping("/daily")
    public DailyGetResponse getDailyMenus(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "8") int limit,
            @AuthenticationPrincipal User user) {
        log.info("[getDailyMenus]");
        return menuService.getMenuInfos(page, limit, user.getId(), user.getProjectId());
    }

    @GetMapping("/{id}")
    public DailyDetailGetResponse getDailyMenuDetail(
            @PathVariable Long id,
            @AuthenticationPrincipal User user
    ) {
        log.info("[Controller] menuId = {}", id);
        return menuService.getMenuDetail(user.getId(), id, user.getProjectId());
    }

    @GetMapping("/ingredients")
    public List<AllMenuIngredientsGetResponse> getAllMenuIngredients(
            @AuthenticationPrincipal User user
    ) {
        log.info("[getAllMenuIngredients]");
        return menuService.getAllData(user.getId(), user.getProjectId());
    }

    @PostMapping("/{id}/check")
    public CheckAddResponse addCheck(
            @PathVariable Long id,
            @AuthenticationPrincipal User user) {
        boolean checked = menuService.addCheck(id, user.getId(), user.getProjectId());
        return new CheckAddResponse(checked);
    }

    @PostMapping("/{id}/favorite")
    public FavoriteAddResponse addFavorite(
            @PathVariable Long id,
            @AuthenticationPrincipal User user) {
        boolean favorite = menuService.addFavorite(id, user.getId(), user.getProjectId());
        return new FavoriteAddResponse(favorite);
    }

    @GetMapping("/favorites")
    public FavoritesGetResponse getFavorites(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "8") int limit,
            @AuthenticationPrincipal User user) {
        return menuService.getFavoriteMenuInfos(page, limit, user.getId(), user.getProjectId());
    }

    @GetMapping("/{id}/comment")
    public CommentGetResponse getComment(
            @PathVariable("id") Long menuId,
            @AuthenticationPrincipal User user
    ) {
        return commentService.getComment(user.getId(), menuId, user.getProjectId());
    }

    @PostMapping("/{id}/comment")
    public CommentSaveResponse saveComment(
            @PathVariable("id") Long menuId,
            @Valid @RequestBody CommentSaveRequest dto,
            @AuthenticationPrincipal User user) {
        return commentService.updateComment(user.getId(), menuId, dto.content(), user.getProjectId());
    }

    @DeleteMapping("/{id}/comment")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteComment(
            @PathVariable("id") Long menuId,
            @AuthenticationPrincipal User user) {
        commentService.deleteComment(user.getId(), menuId, user.getProjectId());
    }
}
