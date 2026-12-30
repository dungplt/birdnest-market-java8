package com.birdnest.market.listing.repository;

import com.birdnest.market.listing.entity.Tag;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Data access for the tags. */
public interface TagRepository extends JpaRepository<Tag, String> {

  /**
   * Adds a tag that is switched on, in one statement, so two requests cannot race.
   *
   * @param code the code
   * @param nameVi the Vietnamese name
   * @param nameEn the English name
   * @param special true when only an admin puts the tag on a post
   * @param startsAt the start of the period, or null
   * @param endsAt the end of the period, or null
   * @return 1 when the row is added, 0 when the code exists
   */
  @Modifying
  // Hibernate binds a null date of a native query as bytea. The cast to text makes it a plain null.
  @Query(value = "INSERT INTO tag (code, name_vi, name_en, special, active, starts_at, ends_at) "
      + "VALUES (:code, :nameVi, :nameEn, :special, TRUE, "
      + "CAST(CAST(:startsAt AS varchar) AS timestamptz), "
      + "CAST(CAST(:endsAt AS varchar) AS timestamptz)) ON CONFLICT (code) DO NOTHING",
      nativeQuery = true)
  int insertIfAbsent(@Param("code") String code, @Param("nameVi") String nameVi,
      @Param("nameEn") String nameEn, @Param("special") boolean special,
      @Param("startsAt") Instant startsAt, @Param("endsAt") Instant endsAt);

  /**
   * Loads all tags and locks them until the end of the transaction. It must be the first load of
   * tags in the transaction, so the values are the newest ones. A JPA write lock is stronger: it
   * blocks the foreign key checks of {@code listing_tag}, and can deadlock with a seller's edit.
   *
   * @return the tags, by code
   */
  @Query(value = "SELECT * FROM tag ORDER BY code FOR NO KEY UPDATE", nativeQuery = true)
  List<Tag> lockAll();

  /**
   * Counts the switched-on posts of each tag.
   * shortcut: counts all tag rows on each read, use a stored count when the table is large.
   *
   * @return pairs of the tag code and the number of posts
   */
  @Query("SELECT row.tag.code, COUNT(row) FROM ListingTag row "
      + "WHERE row.listing.active = TRUE GROUP BY row.tag.code")
  List<Object[]> countPosts();

  /**
   * Returns the order of tags for visitors and sellers, from the use of the tags now.
   *
   * @return the order
   */
  default Comparator<Tag> displayOrder() {
    return Tag.displayOrder(countPosts().stream()
        .collect(Collectors.toMap(pair -> (String) pair[0], pair -> (Long) pair[1])));
  }
}
