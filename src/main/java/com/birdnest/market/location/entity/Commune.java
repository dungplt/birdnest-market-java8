package com.birdnest.market.location.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/** A commune, ward, or town inside a province. Maps table {@code commune}. */
@Entity
@Table(name = "commune")
public class Commune {

  @Id
  @Column(name = "code")
  private String code;

  @Column(name = "name")
  private String name;

  @Column(name = "province_code")
  private String provinceCode;

  /** Creates an empty entity for JPA. */
  public Commune() {}

  public String getCode() {
    return code;
  }

  public String getName() {
    return name;
  }

  public String getProvinceCode() {
    return provinceCode;
  }
}
