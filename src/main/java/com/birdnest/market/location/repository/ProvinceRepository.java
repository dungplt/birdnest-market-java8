package com.birdnest.market.location.repository;

import com.birdnest.market.location.entity.Province;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Data access for {@link Province}. */
public interface ProvinceRepository extends JpaRepository<Province, String> {

  /**
   * Returns all provinces, sorted by code.
   *
   * @return the provinces
   */
  List<Province> findAllByOrderByCodeAsc();
}
