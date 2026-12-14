package msps.back.repository;

import msps.back.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByProviderAndProviderId(String provider, String providerId);

    @Query("select u " +
            "from User u " +
            "left join fetch u.project " +
            "where u.id = :userId")
    Optional<User> findWithProjectById(Long userId);
}
