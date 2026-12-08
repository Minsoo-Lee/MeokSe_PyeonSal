package msps.back.service;

import lombok.RequiredArgsConstructor;
import msps.back.dto.response.ProjectGetResponse;
import msps.back.entity.Project;
import msps.back.repository.ProjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepository projectRepository;

    @Transactional(readOnly = true)
    public List<ProjectGetResponse> getAllProjectInfos() {
        return projectRepository.findAll().stream()
                .map(p -> new ProjectGetResponse(p.getId(), p.getName()))
                .toList();
    }
}
