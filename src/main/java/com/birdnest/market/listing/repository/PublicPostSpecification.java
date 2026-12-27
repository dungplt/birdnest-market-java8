package com.birdnest.market.listing.repository;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.entity.SellerRequest;
import com.birdnest.market.account.entity.SellerRequestStatus;
import com.birdnest.market.listing.dto.PostSort;
import com.birdnest.market.listing.entity.Listing;
import com.birdnest.market.listing.entity.ListingLine;
import com.birdnest.market.location.entity.Commune;
import com.birdnest.market.product.entity.ProductCode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Expression;
import javax.persistence.criteria.Join;
import javax.persistence.criteria.Order;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;
import javax.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

/**
 * The conditions and the order of a public list of posts. The specification sets the order
 * itself, so the page request must have no sort.
 */
public final class PublicPostSpecification {

  /** SQL function of migration V11: the text has all the words, without accents and case. */
  private static final String SEARCH_MATCHES = "search_matches";

  /** Stands between the title and the seller name. No word can hold it. */
  private static final String LINE_BREAK = "\n";

  private PublicPostSpecification() {}

  /**
   * Builds the specification. A post is public when it is on, and its seller has the seller flag
   * and is not locked ({@link ListingRepository#PUBLIC_CONDITION}).
   *
   * @param sellerId the seller to keep, or null for all sellers
   * @param productCode the product type to keep, or null for all types
   * @param words the words that the title or the seller name must hold, may be empty
   * @param provinceCodes the seller provinces to keep, or empty for all
   * @param sort the order
   * @return the specification
   */
  public static Specification<Listing> of(Long sellerId, ProductCode productCode,
      Collection<String> words, Collection<String> provinceCodes, PostSort sort) {
    return (post, query, builder) -> {
      // A post has one line (V10), so the join does not repeat a post.
      Join<Listing, ListingLine> line = post.join("lines");
      List<Predicate> conditions = new ArrayList<>();
      conditions.add(builder.isTrue(post.get("active")));
      conditions.add(publicSeller(post, query, builder, provinceCodes));
      if (sellerId != null) {
        conditions.add(builder.equal(post.get("sellerId"), sellerId));
      }
      if (productCode != null) {
        conditions.add(builder.equal(line.get("productCode"), productCode));
      }
      if (!words.isEmpty()) {
        // concat_ws skips the name when the seller has none.
        Expression<String> content = builder.function("concat_ws", String.class,
            builder.literal(LINE_BREAK), post.get("title"), sellerName(post, query, builder));
        conditions.add(builder.isTrue(builder.function(SEARCH_MATCHES, Boolean.class, content,
            builder.literal(String.join(" ", words)))));
      }
      // The count query of the page takes no order.
      if (!Long.class.equals(query.getResultType())) {
        query.orderBy(orders(post, line, builder, sort));
      }
      return builder.and(conditions.toArray(new Predicate[0]));
    };
  }

  private static Predicate publicSeller(Root<Listing> post, CriteriaQuery<?> query,
      CriteriaBuilder builder, Collection<String> provinceCodes) {
    Subquery<Long> seller = query.subquery(Long.class);
    Root<AppUser> user = seller.from(AppUser.class);
    List<Predicate> conditions = new ArrayList<>();
    conditions.add(builder.equal(user.get("id"), post.get("sellerId")));
    conditions.add(builder.isTrue(user.get("seller")));
    conditions.add(builder.isFalse(user.get("locked")));
    if (!provinceCodes.isEmpty()) {
      Root<Commune> commune = seller.from(Commune.class);
      conditions.add(builder.equal(commune.get("code"), user.get("communeCode")));
      conditions.add(commune.get("provinceCode").in(provinceCodes));
    }
    seller.select(user.get("id")).where(conditions.toArray(new Predicate[0]));
    return builder.exists(seller);
  }

  /** The business name of the approved seller request with the highest ID. */
  private static Subquery<String> sellerName(Root<Listing> post, CriteriaQuery<?> query,
      CriteriaBuilder builder) {
    Subquery<String> name = query.subquery(String.class);
    Root<SellerRequest> request = name.from(SellerRequest.class);
    Subquery<Long> newest = name.subquery(Long.class);
    Root<SellerRequest> approved = newest.from(SellerRequest.class);
    newest.select(builder.max(approved.get("id"))).where(
        builder.equal(approved.get("userId"), post.get("sellerId")),
        builder.equal(approved.get("status"), SellerRequestStatus.APPROVED));
    name.select(request.get("businessName")).where(builder.equal(request.get("id"), newest));
    return name;
  }

  private static List<Order> orders(Root<Listing> post, Join<Listing, ListingLine> line,
      CriteriaBuilder builder, PostSort sort) {
    List<Order> orders = new ArrayList<>();
    if (sort != PostSort.NEWEST) {
      // sign(grams) is 1 in stock and 0 out of stock.
      orders.add(builder.desc(builder.function("sign", Double.class, line.get("grams"))));
      Expression<Long> price = line.get("pricePer100g");
      orders.add(sort == PostSort.PRICE_ASC ? builder.asc(price) : builder.desc(price));
    }
    orders.add(builder.desc(post.get("createdAt")));
    orders.add(builder.desc(post.get("id")));
    return orders;
  }
}
