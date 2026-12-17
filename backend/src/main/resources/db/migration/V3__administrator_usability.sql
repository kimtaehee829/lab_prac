ALTER TABLE news ADD COLUMN body_html MEDIUMTEXT NULL;
ALTER TABLE research_theme ADD COLUMN description_html MEDIUMTEXT NULL;

-- A permanent row serializes catalogue writes, including inserts into an empty catalogue.
CREATE TABLE content_order_lock (
    catalogue VARCHAR(20) NOT NULL PRIMARY KEY
);
INSERT INTO content_order_lock (catalogue) VALUES ('members'), ('themes');
