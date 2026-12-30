package com.birdnest.market.listing.repository;

import com.birdnest.market.account.entity.SellerRequest;
import com.birdnest.market.account.entity.SellerRequestStatus;
import com.birdnest.market.listing.entity.Listing;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Data access for {@link Listing}. */
public interface ListingRepository
    extends JpaRepository<Listing, Long>, JpaSpecificationExecutor<Listing> {

  /** The rule that the seller of a post can sell, as a JPQL condition on the alias {@code l}. */
  String SELLER_CONDITION = "exists (select u.id from AppUser u "
      + "where u.id = l.sellerId and u.seller = true and u.locked = false)";

  /** The rule of a public post, as a JPQL condition on the alias {@code l}. */
  String PUBLIC_CONDITION = "l.active = true and " + SELLER_CONDITION;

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
   * Finds a public post by its ID.
   *
   * @param id the post ID
   * @return the post, or empty when it is not public
   */
  @Query("select l from Listing l where l.id = :id and " + PUBLIC_CONDITION)
  Optional<Listing> findPublicById(@Param("id") Long id);

  /**
   * Finds a post that a visitor can read by its ID. It can be switched off, so use
   * {@link #findPublicById} for a purchase.
   *
   * @param id the post ID
   * @return the post, or empty when its seller is locked or cannot sell
   */
  @Query("select l from Listing l where l.id = :id and " + SELLER_CONDITION)
  Optional<Listing> findReadableById(@Param("id") Long id);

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
   * Counts the switched-on posts of a seller.
   *
   * @param sellerId the seller ID
   * @return the number of posts
   */
  long countBySellerIdAndActiveTrue(Long sellerId);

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
