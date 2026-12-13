CREATE TABLE IF NOT EXISTS mountain_theme_settings
(
    theme      varchar(20)  not null
        primary key
        constraint mountain_theme_settings_theme_check
            check (theme in ('SNOW', 'SUNRISE')),
    created_at timestamp(6) not null,
    updated_at timestamp(6) not null,
    is_active  boolean      not null
);

INSERT INTO mountain_theme_settings (theme, created_at, updated_at, is_active)
VALUES ('SNOW', now(), now(), false),
       ('SUNRISE', now(), now(), false)
ON CONFLICT (theme) DO NOTHING;
