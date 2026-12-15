package com.birdnest.market.location.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/** A province or a city under the central government. Maps table {@code province}. */
@Entity
@Table(name = "province")
public class Province {

  @Id
  @Column(name = "code")
  private String code;

  @Column(name = "name")
  private String name;

  /** Creates an empty entity for JPA. */
  public Province() {}

  public String getCode() {
    return code;
  }

  public String getName() {
    return name;
  }
}
