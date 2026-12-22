package github.datolato.vinylcrm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/** Событие для персональной ленты: ADDED — релиз в коллекции, WANTED — «хочу». */
@Entity
@Table(name = "events")
public class Event {

    public static final String ADDED = "ADDED";
    public static final String WANTED = "WANTED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Автор события (добавил/пожелал). */
    @ManyToOne
    private User user;

    @Column(name = "event_type", nullable = false)
    private String type;

    @Column(name = "discogs_id", nullable = false)
    private Long discogsId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public Long getDiscogsId() { return discogsId; }
    public void setDiscogsId(Long discogsId) { this.discogsId = discogsId; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
