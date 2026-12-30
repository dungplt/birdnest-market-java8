package com.birdnest.market.listing.repository;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.entity.SellerRequest;
import com.birdnest.market.account.entity.SellerRequestStatus;
import com.birdnest.market.listing.dto.PostSort;
import com.birdnest.market.listing.entity.Listing;
import com.birdnest.market.listing.entity.ListingLine;
import com.birdnest.market.listing.entity.ListingTag;
import com.birdnest.market.listing.entity.Tag;
import com.birdnest.market.location.entity.Commune;
import com.birdnest.market.product.entity.ProductCode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Expression;
import javax.persistence.criteria.Join;
import javax.persistence.criteria.Order;
import javax.persistence.criteria.Path;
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

  /** SQL function of migration V11: the text without accents and capital letters. */
  private static final String SEARCH_TEXT = "search_text";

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
   * @param tagCodes the tags, one of which must count on the post, or empty for all posts
   * @param sort the order, or null when the request has none
   * @param now the time of the request, for the ends of tags and priorities
   * @return the specification
   */
  public static Specification<Listing> of(Long sellerId, ProductCode productCode,
      Collection<String> words, Collection<String> provinceCodes, Collection<String> tagCodes,
      PostSort sort, Instant now) {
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
      if (!tagCodes.isEmpty()) {
        conditions.add(hasTag(post, query, builder, tagCodes, now));
      }
      // The count query of the page takes no order.
      if (!Long.class.equals(query.getResultType())) {
        query.orderBy(orders(post, line, query, builder, tagCodes, sort, now));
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

  /** At least one of the tags counts on the post. */
  private static Predicate hasTag(Root<Listing> post, CriteriaQuery<?> query,
      CriteriaBuilder builder, Collection<String> tagCodes, Instant now) {
    Subquery<Integer> tagged = query.subquery(Integer.class);
    Root<ListingTag> row = tagged.from(ListingTag.class);
    tagged.select(builder.literal(1)).where(countingRows(post, row, builder, tagCodes, now));
    return builder.exists(tagged);
  }

  /** How many of the tags count on the post. */
  private static Expression<Long> tagCount(Root<Listing> post, CriteriaQuery<?> query,
      CriteriaBuilder builder, Collection<String> tagCodes, Instant now) {
    Subquery<Long> count = query.subquery(Long.class);
    Root<ListingTag> row = count.from(ListingTag.class);
    count.select(builder.count(row.get("listing")))
        .where(countingRows(post, row, builder, tagCodes, now));
    // Hibernate 5.6 takes a subquery in "order by" only as an argument of a function.
    return builder.coalesce(count, 0L);
  }

  /** The rows of the post for these tags that count: the tag is open and the row has not ended. */
  private static Predicate[] countingRows(Root<Listing> post, Root<ListingTag> row,
      CriteriaBuilder builder, Collection<String> tagCodes, Instant now) {
    Join<ListingTag, Tag> tag = row.join("tag");
    Path<Instant> start = tag.get("startsAt");
    return new Predicate[] {
        builder.equal(row.get("listing"), post),
        tag.get("code").in(tagCodes),
        builder.isTrue(tag.get("active")),
        builder.or(builder.isNull(start), builder.lessThanOrEqualTo(start, now)),
        notEnded(builder, tag.get("endsAt"), now),
        notEnded(builder, row.get("endsAt"), now)};
  }

  private static Predicate notEnded(CriteriaBuilder builder, Path<Instant> end, Instant now) {
    return builder.or(builder.isNull(end), builder.greaterThan(end, now));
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
      CriteriaQuery<?> query, CriteriaBuilder builder, Collection<String> tagCodes, PostSort sort,
      Instant now) {
    List<Order> orders = new ArrayList<>();
    if (tagCodes.size() > 1) {
      orders.add(builder.desc(tagCount(post, query, builder, tagCodes, now)));
      if (sort == null) {
        orders.add(builder.asc(
            builder.function(SEARCH_TEXT, String.class, post.<String>get("title"))));
        orders.add(builder.desc(post.get("id")));
        return orders;
      }
    }
    if (sort == PostSort.PRICE_ASC || sort == PostSort.PRICE_DESC
        || sort == PostSort.PRIORITY) {
      // sign(grams) is 1 in stock and 0 out of stock.
      orders.add(builder.desc(builder.function("sign", Double.class, line.get("grams"))));
      if (sort == PostSort.PRIORITY) {
        orders.add(builder.desc(builder.<Integer>selectCase()
            .when(notEnded(builder, post.get("priorityEndsAt"), now),
                post.<Integer>get("priority"))
            .otherwise(0)));
      } else {
        Expression<Long> price = line.get("pricePer100g");
        orders.add(sort == PostSort.PRICE_ASC ? builder.asc(price) : builder.desc(price));
      }
    }
    orders.add(builder.desc(post.get("createdAt")));
    orders.add(builder.desc(post.get("id")));
    return orders;
  }
}
