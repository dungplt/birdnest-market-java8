package com.birdnest.market.location.repository;

import com.birdnest.market.location.entity.Commune;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Data access for {@link Commune}. */
public interface CommuneRepository extends JpaRepository<Commune, String> {

  /**
   * Returns the communes of a province, sorted by code.
   *
   * @param provinceCode the province code
   * @return the communes, may be empty
   */
  List<Commune> findByProvinceCodeOrderByCodeAsc(String provinceCode);
}
