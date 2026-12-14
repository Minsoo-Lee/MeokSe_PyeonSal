package msps.back.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import msps.back.dto.response.AuthResponse;
import msps.back.entity.Project;
import msps.back.entity.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/auth/me")
public class AuthController {

    @Value("${app.version}")
    private String appVersion;

    @Value("${app.update-note:}")
    private String updateNote;

    @GetMapping
    public AuthResponse auth(@AuthenticationPrincipal User user) {
        Project p = user.getProject();
        return new AuthResponse(
                user.getEmail(),
                user.getName(),
                user.isNicknameSet(),
                appVersion,
                updateNote,
                user.getLastSeenVersion(),
                (p == null) ? null : new AuthResponse.ProjectAuthResponse(p.getId(), p.getName())
        );
    }
}
