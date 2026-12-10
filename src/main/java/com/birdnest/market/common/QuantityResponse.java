package com.birdnest.market.common;

/** A quantity in the API response format. */
public class QuantityResponse {

  private final long grams;
  private final long kg;
  private final long gramPart;
  private final String text;

  /**
   * Creates the quantity.
   *
   * @param grams the total grams
   * @param kg the kilogram part
   * @param gramPart the gram part, below 1000
   * @param text the text, for example "1 kg 50 g"
   */
  public QuantityResponse(long grams, long kg, long gramPart, String text) {
    this.grams = grams;
    this.kg = kg;
    this.gramPart = gramPart;
    this.text = text;
  }

  /**
   * Returns the total grams.
   *
   * @return the grams
   */
  public long getGrams() {
    return grams;
  }

  /**
   * Returns the kilogram part.
   *
   * @return the kilograms
   */
  public long getKg() {
    return kg;
  }

  /**
   * Returns the gram part.
   *
   * @return the grams below 1000
   */
  public long getG() {
    return gramPart;
  }

  /**
   * Returns the quantity text.
   *
   * @return the text, for example "1 kg 50 g"
   */
  public String getText() {
    return text;
  }
}
