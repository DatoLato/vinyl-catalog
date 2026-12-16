package github.datolato.vinylcrm.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Кэш релиза из Discogs. Уникален по discogs_id. */
@Entity
@Table(name = "releases")
public class Release {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "discogs_id", nullable = false, unique = true)
    private Long discogsId;

    @Column(nullable = false)
    private String artist;

    @Column(nullable = false)
    private String title;

    private Integer year;

    private String country;

    private String label;

    @Column(name = "catalog_number")
    private String catalogNumber;

    private String format;

    /** Цвет/вариант винила из описаний формата Discogs ("Red", "Coke Bottle Clear"). */
    private String color;

    @Column(name = "cover_url")
    private String coverUrl;

    @Column(name = "cover_thumb_url")
    private String coverThumbUrl;

    @Column(name = "resource_url")
    private String resourceUrl;

    /** Полный JSON-ответ Discogs (jsonb). */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    private String raw = "{}";

    @Column(name = "fetched_at", nullable = false)
    private Instant fetchedAt = Instant.now();

    @OneToMany(mappedBy = "release", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<ReleaseTrack> tracks = new ArrayList<>();

    public Long getId() { return id; }
    public Long getDiscogsId() { return discogsId; }
    public void setDiscogsId(Long v) { this.discogsId = v; }
    public String getArtist() { return artist; }
    public void setArtist(String v) { this.artist = v; }
    public String getTitle() { return title; }
    public void setTitle(String v) { this.title = v; }
    public Integer getYear() { return year; }
    public void setYear(Integer v) { this.year = v; }
    public String getCountry() { return country; }
    public void setCountry(String v) { this.country = v; }
    public String getLabel() { return label; }
    public void setLabel(String v) { this.label = v; }
    public String getCatalogNumber() { return catalogNumber; }
    public void setCatalogNumber(String v) { this.catalogNumber = v; }
    public String getFormat() { return format; }
    public void setFormat(String v) { this.format = v; }
    public String getColor() { return color; }
    public void setColor(String v) { this.color = v; }
    public String getCoverUrl() { return coverUrl; }
    public void setCoverUrl(String v) { this.coverUrl = v; }
    public String getCoverThumbUrl() { return coverThumbUrl; }
    public void setCoverThumbUrl(String v) { this.coverThumbUrl = v; }
    public String getResourceUrl() { return resourceUrl; }
    public void setResourceUrl(String v) { this.resourceUrl = v; }
    public String getRaw() { return raw; }
    public void setRaw(String v) { this.raw = v; }
    public Instant getFetchedAt() { return fetchedAt; }
    public void setFetchedAt(Instant v) { this.fetchedAt = v; }
    public List<ReleaseTrack> getTracks() { return tracks; }
}
