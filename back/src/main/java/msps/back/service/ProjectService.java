package msps.back.service;

import lombok.RequiredArgsConstructor;
import msps.back.dto.response.ProjectChoiceResponse;
import msps.back.dto.response.ProjectGetResponse;
import msps.back.entity.Project;
import msps.back.entity.User;
import msps.back.repository.ProjectRepository;
import msps.back.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<ProjectGetResponse> getAllProjectInfos() {
        return projectRepository.findAll().stream()
                .map(p -> new ProjectGetResponse(p.getId(), p.getName()))
                .toList();
    }

    public ProjectChoiceResponse saveProjectToUser(Long projectId, Long userId) {
        User user = userRepository.findById(userId).orElseThrow();
        Project project = projectRepository.findById(projectId).orElseThrow();
        return new ProjectChoiceResponse(user.assignProject(project));
    }
}
