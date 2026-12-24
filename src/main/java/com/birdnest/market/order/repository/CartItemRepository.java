package com.birdnest.market.order.repository;

import com.birdnest.market.order.entity.CartItem;
import com.birdnest.market.order.entity.CartItemId;
import com.birdnest.market.product.entity.ProductCode;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Data access for {@link CartItem}. */
public interface CartItemRepository extends JpaRepository<CartItem, CartItemId> {

  /**
   * Returns the items of the cart of a buyer.
   *
   * @param buyerId the buyer ID
   * @return the items, empty when the cart is empty
   */
  List<CartItem> findByBuyerId(Long buyerId);

  /**
   * Finds one item of the cart of a buyer.
   *
   * @param buyerId the buyer ID
   * @param listingId the post ID
   * @param productCode the product type
   * @return the item, or empty when it is not in the cart
   */
  Optional<CartItem> findByBuyerIdAndListingIdAndProductCode(Long buyerId, Long listingId,
      ProductCode productCode);

  /**
   * Removes one item of the cart of a buyer. The caller runs this in a transaction.
   *
   * @param buyerId the buyer ID
   * @param listingId the post ID
   * @param productCode the product type
   */
  void deleteByBuyerIdAndListingIdAndProductCode(Long buyerId, Long listingId,
      ProductCode productCode);

  /**
   * Removes all items of the cart of a buyer. The caller runs this in a transaction.
   *
   * @param buyerId the buyer ID
   */
  void deleteByBuyerId(Long buyerId);

  /**
   * Returns the distinct IDs of the sellers of the posts in the cart of a buyer. No entity is
   * loaded.
   *
   * @param buyerId the buyer ID
   * @return the seller IDs, in no fixed order
   */
  @Query("select distinct l.sellerId from CartItem c, Listing l "
      + "where c.buyerId = :buyerId and l.id = c.listingId")
  List<Long> findSellerIdsOfCart(@Param("buyerId") Long buyerId);
}
