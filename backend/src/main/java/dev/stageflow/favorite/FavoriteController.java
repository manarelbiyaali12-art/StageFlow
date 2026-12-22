package dev.stageflow.favorite;

import java.util.List;

import dev.stageflow.favorite.FavoriteService.FavoriteDto;
import dev.stageflow.security.AuthUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Favorites")
@RestController
@RequestMapping("/api/v1/me/favorites")
public class FavoriteController {

    private final FavoriteService service;

    public FavoriteController(FavoriteService service) {
        this.service = service;
    }

    @GetMapping
    public List<FavoriteDto> list(@AuthenticationPrincipal AuthUser user) {
        return service.list(user.id());
    }

    @GetMapping("/ids")
    public List<Long> ids(@AuthenticationPrincipal AuthUser user) {
        return service.ids(user.id());
    }

    @PutMapping("/{offerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void add(@AuthenticationPrincipal AuthUser user, @PathVariable Long offerId) {
        service.add(user.id(), offerId);
    }

    @DeleteMapping("/{offerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal AuthUser user, @PathVariable Long offerId) {
        service.remove(user.id(), offerId);
    }
}
