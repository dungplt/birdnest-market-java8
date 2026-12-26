-- True when the content has each of the words (split by one space), without accents and capital
-- letters. The content is changed once, not once per word, so a long search stays fast.
CREATE FUNCTION search_matches(content text, words text) RETURNS boolean
  LANGUAGE plpgsql STABLE
  AS $$
DECLARE
  plain text := search_text(content);
  word text;
BEGIN
  FOREACH word IN ARRAY string_to_array(search_text(words), ' ') LOOP
    IF strpos(plain, word) = 0 THEN
      RETURN false;
    END IF;
  END LOOP;
  RETURN true;
END
$$;
