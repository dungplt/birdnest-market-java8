package com.birdnest.market.listing.entity;

import java.time.Instant;
import java.util.Comparator;
import java.util.Map;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/** A mark that a post can have. Maps table {@code tag}. */
@Entity
@Table(name = "tag")
public class Tag {

  /** The order of the admin list: special tags first, then by code. */
  public static final Comparator<Tag> ADMIN_ORDER =
      Comparator.comparing((Tag tag) -> !tag.isSpecial()).thenComparing(Tag::getCode);

  @Id
  @Column(name = "code")
  private String code;

  @Column(name = "name_vi")
  private String nameVi;

  @Column(name = "name_en")
  private String nameEn;

  @Column(name = "special")
  private boolean special;

  @Column(name = "active")
  private boolean active;

  @Column(name = "starts_at")
  private Instant startsAt;

  @Column(name = "ends_at")
  private Instant endsAt;

  /** Creates an empty entity for JPA. */
  public Tag() {}

  /**
   * Creates a tag. The code and the special mark never change.
   *
   * @param code the code
   * @param special true when only an admin puts the tag on a post
   */
  public Tag(String code, boolean special) {
    this.code = code;
    this.special = special;
  }

  public String getCode() {
    return code;
  }

  public String getNameVi() {
    return nameVi;
  }

  public void setNameVi(String nameVi) {
    this.nameVi = nameVi;
  }

  public String getNameEn() {
    return nameEn;
  }

  public void setNameEn(String nameEn) {
    this.nameEn = nameEn;
  }

  public boolean isSpecial() {
    return special;
  }

  public boolean isActive() {
    return active;
  }

  public void setActive(boolean active) {
    this.active = active;
  }

  public Instant getStartsAt() {
    return startsAt;
  }

  public Instant getEndsAt() {
    return endsAt;
  }

  /**
   * Sets the period. Null means no limit on that side.
   *
   * @param startsAt the first time of the period, or null
   * @param endsAt the first time after the period, or null
   */
  public void setPeriod(Instant startsAt, Instant endsAt) {
    this.startsAt = startsAt;
    this.endsAt = endsAt;
  }

  /**
   * Returns the order for visitors and sellers: special tags by code, then common tags with the
   * most used one first. Common tags with the same use are in the order of their codes.
   *
   * @param uses the number of posts of each tag code; a tag without posts can be missing
   * @return the order
   */
  public static Comparator<Tag> displayOrder(Map<String, Long> uses) {
    return Comparator.comparing((Tag tag) -> !tag.isSpecial())
        .thenComparing(tag -> tag.isSpecial() ? 0L : -uses.getOrDefault(tag.getCode(), 0L))
        .thenComparing(Tag::getCode);
  }

  /**
   * Says if the tag is open: switched on, and the time is inside its period. A tag that is not open
   * counts on no post, and a seller cannot set it.
   *
   * @param now the time
   * @return true when the tag is open
   */
  public boolean isOpenAt(Instant now) {
    return active && (startsAt == null || !startsAt.isAfter(now))
        && (endsAt == null || endsAt.isAfter(now));
  }
}
