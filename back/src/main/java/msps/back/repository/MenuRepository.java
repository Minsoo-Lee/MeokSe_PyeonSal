package msps.back.repository;

import msps.back.entity.Menu;
import msps.back.entity.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MenuRepository extends JpaRepository<Menu, Long> {

    int countByDayLessThan(int day);

    Optional<Menu> findFirstByDayLessThanOrderByDayDesc(Integer day);
    Optional<Menu> findFirstByDayGreaterThanOrderByDayAsc(Integer day);

    Page<Menu> findAllByOrderByDayAsc(Pageable pageable);

    int countByProject_IdAndDayLessThan(Long projectId, int dayIsLessThan);

    Optional<Menu> findFirstByProject_IdAndDayLessThanOrderByDayDesc(Long projectId, int dayIsLessThan);
    Optional<Menu> findFirstByProject_IdAndDayGreaterThanOrderByDayAsc(Long projectId, int dayIsGreaterThan);

    Page<Menu> findAllByProject_IdOrderByDayAsc(Long projectId, Pageable pageable);
}
