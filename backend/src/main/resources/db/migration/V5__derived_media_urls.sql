-- Image addresses are now built from storage_key with the current storage settings,
-- so moving image storage needs no data rewrite.
-- Stored news HTML keeps only data-media-id; the API adds src when it returns the body.
-- Only <img> carries a src attribute in sanitized HTML, and quotes in text are escaped as &quot;.
UPDATE news SET body_html = REGEXP_REPLACE(body_html, ' src="[^"]*"', '') WHERE body_html LIKE '%<img%';
ALTER TABLE media DROP COLUMN url;
