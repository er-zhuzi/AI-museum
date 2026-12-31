-- hall 和 exhibit 互相引用，建表时先关闭外键检查
SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE IF NOT EXISTS admin (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(32)  NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    created_at    DATETIME     NOT NULL
) COMMENT '管理员';

CREATE TABLE IF NOT EXISTS hall (
    id               VARCHAR(8)  NOT NULL PRIMARY KEY,
    name             VARCHAR(20) NOT NULL,
    cover_exhibit_id VARCHAR(32) NULL,
    sort_order       INT         NOT NULL DEFAULT 0,
    CONSTRAINT fk_hall_cover FOREIGN KEY (cover_exhibit_id) REFERENCES exhibit (id) ON DELETE SET NULL
) COMMENT '展厅';

CREATE TABLE IF NOT EXISTS exhibit (
    id           VARCHAR(32)  NOT NULL PRIMARY KEY,
    hall_id      VARCHAR(8)   NOT NULL,
    name         VARCHAR(30)  NOT NULL,
    guide_normal TEXT         NOT NULL,
    guide_kids   TEXT         NOT NULL,
    guide_en     TEXT         NOT NULL,
    image_url    VARCHAR(255) NOT NULL,
    created_at   DATETIME     NOT NULL,
    updated_at   DATETIME     NOT NULL,
    CONSTRAINT fk_exhibit_hall FOREIGN KEY (hall_id) REFERENCES hall (id)
) COMMENT '展品';

CREATE TABLE IF NOT EXISTS news (
    id              BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    title           VARCHAR(40)  NOT NULL,
    summary         VARCHAR(60)  NOT NULL,
    content         TEXT         NOT NULL,
    cover_image_url VARCHAR(255) NOT NULL,
    published_date  DATE         NOT NULL,
    created_at      DATETIME     NOT NULL
) COMMENT '宣传内容';

CREATE TABLE IF NOT EXISTS visitor (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    phone       CHAR(11)     NOT NULL UNIQUE,
    name        VARCHAR(12)  NOT NULL,
    avatar_url  VARCHAR(255) NULL,
    points      INT          NOT NULL DEFAULT 0,
    sign_date   DATE         NULL,
    is_manager  TINYINT(1)   NOT NULL DEFAULT 0,
    invite_code CHAR(8)      NOT NULL UNIQUE,
    used_by_id  BIGINT       NULL,
    used_at     DATETIME     NULL,
    created_at  DATETIME     NOT NULL,
    CONSTRAINT fk_visitor_used_by FOREIGN KEY (used_by_id) REFERENCES visitor (id)
) COMMENT '游客';

CREATE TABLE IF NOT EXISTS comment (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    exhibit_id VARCHAR(32)  NOT NULL,
    visitor_id BIGINT       NOT NULL,
    content    VARCHAR(200) NOT NULL,
    created_at DATETIME     NOT NULL,
    CONSTRAINT fk_comment_exhibit FOREIGN KEY (exhibit_id) REFERENCES exhibit (id) ON DELETE CASCADE,
    CONSTRAINT fk_comment_visitor FOREIGN KEY (visitor_id) REFERENCES visitor (id)
) COMMENT '评论';

CREATE TABLE IF NOT EXISTS feedback (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    type       VARCHAR(10)  NOT NULL,
    content    VARCHAR(300) NOT NULL,
    contact    VARCHAR(50)  NULL,
    created_at DATETIME     NOT NULL
) COMMENT '反馈';

CREATE TABLE IF NOT EXISTS wallet (
    id         TINYINT        NOT NULL PRIMARY KEY,
    balance    DECIMAL(12, 2) NOT NULL,
    updated_at DATETIME       NOT NULL
) COMMENT '钱包';

CREATE TABLE IF NOT EXISTS bill (
    id            BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    occurred_at   DATETIME       NOT NULL,
    type          VARCHAR(20)    NOT NULL,
    detail        VARCHAR(120)   NULL,
    amount        DECIMAL(10, 2) NOT NULL,
    balance_after DECIMAL(12, 2) NOT NULL,
    INDEX idx_bill_occurred (occurred_at)
) COMMENT '账单';

CREATE TABLE IF NOT EXISTS points_log (
    id            BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    visitor_id    BIGINT      NOT NULL,
    delta         INT         NOT NULL,
    reason        VARCHAR(20) NOT NULL,
    balance_after INT         NOT NULL,
    created_at    DATETIME    NOT NULL,
    CONSTRAINT fk_points_visitor FOREIGN KEY (visitor_id) REFERENCES visitor (id)
) COMMENT '积分流水';

CREATE TABLE IF NOT EXISTS visit_log (
    id         BIGINT     NOT NULL AUTO_INCREMENT PRIMARY KEY,
    hall_id    VARCHAR(8) NOT NULL,
    visitor_id BIGINT     NULL,
    visited_at DATETIME   NOT NULL,
    INDEX idx_visit_time (visited_at, hall_id),
    CONSTRAINT fk_visit_hall FOREIGN KEY (hall_id) REFERENCES hall (id),
    CONSTRAINT fk_visit_visitor FOREIGN KEY (visitor_id) REFERENCES visitor (id)
) COMMENT '访问记录';

SET FOREIGN_KEY_CHECKS = 1;
