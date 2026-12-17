CREATE TABLE admin_account (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, login_id VARCHAR(32) NOT NULL UNIQUE,
 password_hash VARCHAR(100) NOT NULL, role VARCHAR(20) NOT NULL, active BOOLEAN NOT NULL,
 requires_password_change BOOLEAN NOT NULL, password_changed_at TIMESTAMP(6) NULL,
 credential_version BIGINT NOT NULL DEFAULT 0, version BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE media (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, version BIGINT NOT NULL DEFAULT 0,
 created_at TIMESTAMP(6) NOT NULL, updated_at TIMESTAMP(6) NOT NULL, deleted_at TIMESTAMP(6) NULL,
 storage_key VARCHAR(100) NOT NULL UNIQUE, url VARCHAR(2048) NOT NULL, content_type VARCHAR(50) NOT NULL,
 size_bytes BIGINT NOT NULL, width INT NOT NULL, height INT NOT NULL, alt_text VARCHAR(300) NOT NULL,
 source_credit VARCHAR(500), uploaded_by_id BIGINT, FOREIGN KEY(uploaded_by_id) REFERENCES admin_account(id)
);
CREATE TABLE member (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, version BIGINT NOT NULL DEFAULT 0,
 created_at TIMESTAMP(6) NOT NULL, updated_at TIMESTAMP(6) NOT NULL, deleted_at TIMESTAMP(6) NULL,
 name_ko VARCHAR(100) NOT NULL, name_en VARCHAR(100), role VARCHAR(30) NOT NULL,
 membership_status VARCHAR(20) NOT NULL, bio VARCHAR(5000) NOT NULL, photo_id BIGINT,
 email VARCHAR(254), show_email BOOLEAN NOT NULL, website_url VARCHAR(2048), linkedin_url VARCHAR(2048),
 google_scholar_url VARCHAR(2048), sort_order INT NOT NULL, is_visible BOOLEAN NOT NULL,
 FOREIGN KEY(photo_id) REFERENCES media(id),
 CONSTRAINT member_role CHECK(role IN ('PROFESSOR','POSTDOC','PHD','MS','INTEGRATED','UNDERGRADUATE')),
 CONSTRAINT member_membership CHECK(membership_status IN ('CURRENT','ALUMNI'))
);
CREATE INDEX member_public ON member(deleted_at,is_visible,membership_status,role,sort_order);
CREATE TABLE member_keyword (member_id BIGINT NOT NULL, position INT NOT NULL, keyword VARCHAR(50),
 PRIMARY KEY(member_id,position), FOREIGN KEY(member_id) REFERENCES member(id));
CREATE TABLE research_theme (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, version BIGINT NOT NULL DEFAULT 0,
 created_at TIMESTAMP(6) NOT NULL, updated_at TIMESTAMP(6) NOT NULL, deleted_at TIMESTAMP(6) NULL,
 title VARCHAR(100) NOT NULL, summary VARCHAR(300) NOT NULL, description_markdown MEDIUMTEXT NOT NULL,
 image_id BIGINT, sort_order INT NOT NULL, is_visible BOOLEAN NOT NULL, FOREIGN KEY(image_id) REFERENCES media(id)
);
CREATE INDEX theme_public ON research_theme(deleted_at,is_visible,sort_order);
CREATE TABLE news (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, version BIGINT NOT NULL DEFAULT 0,
 created_at TIMESTAMP(6) NOT NULL, updated_at TIMESTAMP(6) NOT NULL, deleted_at TIMESTAMP(6) NULL,
 title VARCHAR(150) NOT NULL, summary VARCHAR(300) NOT NULL, issue_month VARCHAR(7) NOT NULL,
 category VARCHAR(20) NOT NULL, body_markdown MEDIUMTEXT NOT NULL, status VARCHAR(20) NOT NULL,
 published_at TIMESTAMP(6) NULL, cover_image_id BIGINT, created_by_id BIGINT, updated_by_id BIGINT,
 FOREIGN KEY(cover_image_id) REFERENCES media(id), FOREIGN KEY(created_by_id) REFERENCES admin_account(id),
 FOREIGN KEY(updated_by_id) REFERENCES admin_account(id),
 CONSTRAINT news_status CHECK(status IN ('DRAFT','PUBLISHED','HIDDEN')),
 CONSTRAINT news_category CHECK(category IN ('RESEARCH','PUBLICATION','AWARD','PEOPLE','EVENT','NOTICE'))
);
CREATE INDEX news_public ON news(deleted_at,status,issue_month,published_at,id);
CREATE INDEX news_category ON news(category,status,deleted_at);
CREATE TABLE news_image (news_id BIGINT NOT NULL, media_id BIGINT NOT NULL, position INT NOT NULL,
 PRIMARY KEY(news_id,position), FOREIGN KEY(news_id) REFERENCES news(id), FOREIGN KEY(media_id) REFERENCES media(id));
CREATE INDEX news_image_media ON news_image(media_id);
CREATE TABLE news_member (news_id BIGINT NOT NULL, member_id BIGINT NOT NULL, position INT NOT NULL,
 PRIMARY KEY(news_id,position), FOREIGN KEY(news_id) REFERENCES news(id), FOREIGN KEY(member_id) REFERENCES member(id));
CREATE INDEX news_member_member ON news_member(member_id);
CREATE TABLE news_theme (news_id BIGINT NOT NULL, theme_id BIGINT NOT NULL, position INT NOT NULL,
 PRIMARY KEY(news_id,position), FOREIGN KEY(news_id) REFERENCES news(id), FOREIGN KEY(theme_id) REFERENCES research_theme(id));
CREATE INDEX news_theme_theme ON news_theme(theme_id);
CREATE TABLE theme_member (theme_id BIGINT NOT NULL, member_id BIGINT NOT NULL, position INT NOT NULL,
 PRIMARY KEY(theme_id,position), FOREIGN KEY(theme_id) REFERENCES research_theme(id), FOREIGN KEY(member_id) REFERENCES member(id));
CREATE INDEX theme_member_member ON theme_member(member_id);
CREATE TABLE site_settings (
 id BIGINT NOT NULL PRIMARY KEY, version BIGINT NOT NULL DEFAULT 0, lab_name VARCHAR(100) NOT NULL,
 affiliation VARCHAR(200) NOT NULL, headline VARCHAR(150) NOT NULL, introduction VARCHAR(3000) NOT NULL,
 hero_image_id BIGINT, hero_image_alt VARCHAR(300) NOT NULL, updated_at TIMESTAMP(6) NOT NULL,
 FOREIGN KEY(hero_image_id) REFERENCES media(id)
);
CREATE TABLE site_theme (site_id BIGINT NOT NULL, theme_id BIGINT NOT NULL, position INT NOT NULL,
 PRIMARY KEY(site_id,position), FOREIGN KEY(site_id) REFERENCES site_settings(id), FOREIGN KEY(theme_id) REFERENCES research_theme(id));
CREATE TABLE site_news (site_id BIGINT NOT NULL, news_id BIGINT NOT NULL, position INT NOT NULL,
 PRIMARY KEY(site_id,position), FOREIGN KEY(site_id) REFERENCES site_settings(id), FOREIGN KEY(news_id) REFERENCES news(id));
INSERT INTO site_settings(id,version,lab_name,affiliation,headline,introduction,hero_image_alt,updated_at)
 VALUES (1,0,'HnV Lab','Sahmyook University — School of Artificial Intelligence Convergence',
 'Computer vision and deep learning — practice site',
 'This is an example introduction for the HnV practice website. Replace it with approved lab content before publication.','',CURRENT_TIMESTAMP);
CREATE TABLE login_attempt (bucket_key VARCHAR(64) NOT NULL PRIMARY KEY, window_start TIMESTAMP(6), failures INT NOT NULL, blocked_until TIMESTAMP(6));
CREATE INDEX login_attempt_window ON login_attempt(window_start);
INSERT INTO login_attempt(bucket_key,window_start,failures,blocked_until) VALUES ('mutex',NULL,0,NULL);
CREATE TABLE storage_task (id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, storage_key VARCHAR(100) NOT NULL,
 attempts INT NOT NULL, next_attempt TIMESTAMP(6) NOT NULL, created_at TIMESTAMP(6) NOT NULL);
CREATE INDEX storage_task_due ON storage_task(next_attempt);
CREATE TABLE SPRING_SESSION (
 PRIMARY_ID CHAR(36) NOT NULL, SESSION_ID CHAR(36) NOT NULL, CREATION_TIME BIGINT NOT NULL,
 LAST_ACCESS_TIME BIGINT NOT NULL, MAX_INACTIVE_INTERVAL INT NOT NULL, EXPIRY_TIME BIGINT NOT NULL,
 PRINCIPAL_NAME VARCHAR(100), CONSTRAINT SPRING_SESSION_PK PRIMARY KEY(PRIMARY_ID)
);
CREATE UNIQUE INDEX SPRING_SESSION_IX1 ON SPRING_SESSION(SESSION_ID);
CREATE INDEX SPRING_SESSION_IX2 ON SPRING_SESSION(EXPIRY_TIME);
CREATE INDEX SPRING_SESSION_IX3 ON SPRING_SESSION(PRINCIPAL_NAME);
CREATE TABLE SPRING_SESSION_ATTRIBUTES (
 SESSION_PRIMARY_ID CHAR(36) NOT NULL, ATTRIBUTE_NAME VARCHAR(200) NOT NULL, ATTRIBUTE_BYTES BLOB NOT NULL,
 CONSTRAINT SPRING_SESSION_ATTRIBUTES_PK PRIMARY KEY(SESSION_PRIMARY_ID,ATTRIBUTE_NAME),
 CONSTRAINT SPRING_SESSION_ATTRIBUTES_FK FOREIGN KEY(SESSION_PRIMARY_ID) REFERENCES SPRING_SESSION(PRIMARY_ID) ON DELETE CASCADE
);
