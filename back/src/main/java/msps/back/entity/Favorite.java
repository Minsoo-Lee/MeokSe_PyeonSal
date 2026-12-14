package msps.back.entity;

import jakarta.persistence.*;
import lombok.Builder;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.slf4j.Slf4j;
import msps.back.entity.base.CreatedTimeBaseEntity;
import msps.back.entity.base.TimeBaseEntity;

@Slf4j
@Entity
@Getter
@ToString
public class Favorite extends CreatedTimeBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "favorite_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "menu_id", nullable = false)
    private Menu menu;

    public Favorite() {
    }

    @Builder
    public Favorite(User user, Menu menu) {
        this.user = user;
        this.menu = menu;
    }
}
