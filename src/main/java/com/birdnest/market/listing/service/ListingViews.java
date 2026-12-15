package com.birdnest.market.listing.service;

import com.birdnest.market.account.entity.AppUser;
import com.birdnest.market.account.entity.SellerRequest;
import com.birdnest.market.account.entity.SellerRequestStatus;
import com.birdnest.market.listing.dto.SellerResponse;
import com.birdnest.market.listing.repository.ListingRepository;
import com.birdnest.market.location.dto.PlaceResponse;
import com.birdnest.market.location.entity.Commune;
import com.birdnest.market.location.entity.Province;
import com.birdnest.market.location.repository.CommuneRepository;
import com.birdnest.market.location.repository.ProvinceRepository;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Builds the seller block of a post. Posts of the seller and of the public pages share it. */
@Component
public class ListingViews {

  private static final String STORE_NAME_PREFIX = "Store ";

  private final ListingRepository listings;
  private final CommuneRepository communes;
  private final ProvinceRepository provinces;

  /**
   * Creates the helper.
   *
   * @param listings data access for posts, and the batch query of the shop names
   * @param communes data access for communes, to read the commune names
   * @param provinces data access for provinces, to read the province names
   */
  public ListingViews(ListingRepository listings, CommuneRepository communes,
      ProvinceRepository provinces) {
    this.listings = listings;
    this.communes = communes;
    this.provinces = provinces;
  }

  /**
   * Builds the seller block of one seller. The name is the business name of the newest approved
   * request. A seller without one gets the name "Store" and the seller ID.
   *
   * @param seller the seller
   * @return the seller block
   */
  public SellerResponse seller(AppUser seller) {
    return sellers(Collections.singletonList(seller)).get(seller.getId());
  }

  /**
   * Builds the seller blocks of several sellers with a fixed number of queries: one for the shop
   * names, one for the communes, and one for the provinces.
   *
   * @param sellers the sellers
   * @return the seller blocks, by seller ID
   */
  public Map<Long, SellerResponse> sellers(Collection<AppUser> sellers) {
    if (sellers.isEmpty()) {
      return Collections.emptyMap();
    }
    List<Long> sellerIds = sellers.stream().map(AppUser::getId).collect(Collectors.toList());
    // The requests come newest first, so the first name of a seller wins.
    Map<Long, String> names = listings
        .findRequestsByUserIdsAndStatus(sellerIds, SellerRequestStatus.APPROVED).stream()
        .collect(Collectors.toMap(SellerRequest::getUserId, SellerRequest::getBusinessName,
            (newest, older) -> newest));
    Map<String, Commune> communeByCode = communes.findAllById(
            sellers.stream().map(AppUser::getCommuneCode).filter(Objects::nonNull)
                .collect(Collectors.toList()))
        .stream()
        .collect(Collectors.toMap(Commune::getCode, commune -> commune));
    Map<String, Province> provinceByCode = provinces.findAllById(
            communeByCode.values().stream().map(Commune::getProvinceCode).distinct()
                .collect(Collectors.toList()))
        .stream()
        .collect(Collectors.toMap(Province::getCode, province -> province));
    Map<Long, SellerResponse> blocks = new HashMap<>();
    for (AppUser seller : sellers) {
      Commune commune = communeByCode.get(seller.getCommuneCode());
      Province province = commune == null ? null : provinceByCode.get(commune.getProvinceCode());
      PlaceResponse communePlace = commune == null
          ? null : new PlaceResponse(commune.getCode(), commune.getName());
      PlaceResponse provincePlace = province == null
          ? null : new PlaceResponse(province.getCode(), province.getName());
      String name = names.getOrDefault(seller.getId(), STORE_NAME_PREFIX + seller.getId());
      blocks.put(seller.getId(),
          new SellerResponse(seller.getId(), name, provincePlace, communePlace));
    }
    return blocks;
  }
}
