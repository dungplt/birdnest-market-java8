package com.birdnest.market.listing.repository;

import com.birdnest.market.account.entity.SellerRequest;
import com.birdnest.market.account.entity.SellerRequestStatus;
import com.birdnest.market.listing.entity.Listing;
import com.birdnest.market.product.entity.ProductCode;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Data access for {@link Listing}. */
public interface ListingRepository extends JpaRepository<Listing, Long> {

  /** The rule of a public post, as a JPQL condition on the alias {@code l}. */
  String PUBLIC_CONDITION = "l.active = true and exists (select u.id from AppUser u "
      + "where u.id = l.sellerId and u.seller = true and u.locked = false)";

  /**
   * Finds the seller of a post without loading the post. The order flow uses it to lock the seller
   * row before it reads the post.
   *
   * @param id the post ID
   * @return the seller ID, or empty when no post has this ID
   */
  @Query("select l.sellerId from Listing l where l.id = :id")
  Optional<Long> findSellerIdById(@Param("id") Long id);

  /**
   * Finds a post only when it belongs to the seller. Another seller's post is not found.
   *
   * @param id the post ID
   * @param sellerId the seller ID
   * @return the post, or empty
   */
  Optional<Listing> findByIdAndSellerId(Long id, Long sellerId);

  /**
   * Returns one page of the posts of a seller, on and off.
   *
   * @param sellerId the seller ID
   * @param pageable the page number, the page size, and the sort
   * @return the posts of one page
   */
  Page<Listing> findBySellerId(Long sellerId, Pageable pageable);

  /**
   * Returns one page of the public posts of all sellers. A post is public when it is on, and its
   * seller has the seller flag and is not locked.
   *
   * @param pageable the page number, the page size, and the sort
   * @return the public posts of one page
   */
  @Query(value = "select l from Listing l where " + PUBLIC_CONDITION,
      countQuery = "select count(l) from Listing l where " + PUBLIC_CONDITION)
  Page<Listing> findPublic(Pageable pageable);

  /**
   * Finds a public post by its ID.
   *
   * @param id the post ID
   * @return the post, or empty when it is not public
   */
  @Query("select l from Listing l where l.id = :id and " + PUBLIC_CONDITION)
  Optional<Listing> findPublicById(@Param("id") Long id);

  /**
   * Loads the lines of the posts with the given IDs in one query. The posts stay the same managed
   * instances, so their lines need no query each.
   *
   * @param ids the post IDs, not empty
   * @return the same posts, distinct
   */
  @Query("select distinct l from Listing l left join fetch l.lines where l.id in :ids")
  List<Listing> findWithLinesByIdIn(@Param("ids") Collection<Long> ids);

  /**
   * Returns one page of the switched-on posts of a seller. The caller checks that the seller is
   * public.
   *
   * @param sellerId the seller ID
   * @param pageable the page number, the page size, and the sort
   * @return the posts of one page
   */
  Page<Listing> findBySellerIdAndActiveTrue(Long sellerId, Pageable pageable);

  /**
   * Counts the switched-on posts of a seller.
   *
   * @param sellerId the seller ID
   * @return the number of posts
   */
  long countBySellerIdAndActiveTrue(Long sellerId);

  /**
   * Returns one page of the switched-on posts of a seller that have a line of the given type.
   *
   * @param sellerId the seller ID
   * @param productCode the product type
   * @param pageable the page number, the page size, and the sort
   * @return the posts of one page
   */
  @Query(value = "select l from Listing l where l.sellerId = :sellerId and l.active = true "
      + "and exists (select x.productCode from ListingLine x where x.listing = l "
      + "and x.productCode = :productCode)",
      countQuery = "select count(l) from Listing l where l.sellerId = :sellerId "
      + "and l.active = true and exists (select x.productCode from ListingLine x "
      + "where x.listing = l and x.productCode = :productCode)")
  Page<Listing> findBySellerIdAndLineType(@Param("sellerId") Long sellerId,
      @Param("productCode") ProductCode productCode, Pageable pageable);

  /**
   * Finds the requests of several users with one status, newest first. The first request of a
   * user in the result is the newest one.
   *
   * @param userIds the user IDs, not empty
   * @param status the status to look for
   * @return the requests
   */
  @Query("select r from SellerRequest r where r.userId in :userIds and r.status = :status "
      + "order by r.id desc")
  List<SellerRequest> findRequestsByUserIdsAndStatus(@Param("userIds") Collection<Long> userIds,
      @Param("status") SellerRequestStatus status);
}
