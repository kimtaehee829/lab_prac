CREATE TABLE attachment (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, version BIGINT NOT NULL DEFAULT 0,
 created_at TIMESTAMP(6) NOT NULL, updated_at TIMESTAMP(6) NOT NULL, deleted_at TIMESTAMP(6) NULL,
 storage_key VARCHAR(100) NOT NULL UNIQUE, file_name VARCHAR(255) NOT NULL,
 content_type VARCHAR(150) NOT NULL, size_bytes BIGINT NOT NULL
);
CREATE TABLE news_attachment (
 news_id BIGINT NOT NULL, attachment_id BIGINT NOT NULL, position INT NOT NULL,
 PRIMARY KEY(news_id, position),
 FOREIGN KEY(news_id) REFERENCES news(id), FOREIGN KEY(attachment_id) REFERENCES attachment(id)
);
CREATE TABLE theme_attachment (
 theme_id BIGINT NOT NULL, attachment_id BIGINT NOT NULL, position INT NOT NULL,
 PRIMARY KEY(theme_id, position),
 FOREIGN KEY(theme_id) REFERENCES research_theme(id), FOREIGN KEY(attachment_id) REFERENCES attachment(id)
);
