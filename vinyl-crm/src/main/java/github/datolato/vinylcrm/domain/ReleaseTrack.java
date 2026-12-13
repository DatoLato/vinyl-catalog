package github.datolato.vinylcrm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** Трек релиза; позиция вида "A1"/"B2" кодирует сторону винила. */
@Entity
@Table(name = "release_tracks",
       uniqueConstraints = @UniqueConstraint(columnNames = {"release_id", "position"}))
public class ReleaseTrack {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "release_id", nullable = false)
    private Release release;

    @Column(nullable = false)
    private String position = "";

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String duration = "";

    public Long getId() { return id; }
    public Release getRelease() { return release; }
    public void setRelease(Release r) { this.release = r; }
    public String getPosition() { return position; }
    public void setPosition(String v) { this.position = v; }
    public String getTitle() { return title; }
    public void setTitle(String v) { this.title = v; }
    public String getDuration() { return duration; }
    public void setDuration(String v) { this.duration = v; }
}
