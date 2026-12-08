package msps.back.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import msps.back.dto.request.ProjectChoiceRequest;
import msps.back.dto.response.ProjectChoiceResponse;
import msps.back.dto.response.ProjectGetResponse;
import msps.back.entity.User;
import msps.back.service.ProjectService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/project")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;

    @GetMapping
    public List<ProjectGetResponse> getProjectInfos() {
        return projectService.getAllProjectInfos();
    }

    @PostMapping
    public ProjectChoiceResponse saveProjectToUser(
            @RequestBody ProjectChoiceRequest dto,
            @AuthenticationPrincipal User user
            ) {
        return projectService.saveProjectToUser(dto.projectId(), user.getId());
    }
}
