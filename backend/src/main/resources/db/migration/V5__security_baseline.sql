ALTER TABLE sys_user
    ADD COLUMN failed_login_count INT NOT NULL DEFAULT 0 AFTER locked_until,
    ADD COLUMN token_version INT NOT NULL DEFAULT 0 AFTER failed_login_count,
    ADD KEY idx_user_locked_until (locked_until);
