INSERT INTO mountain_themes (created_at, updated_at, mountain_id, theme, display_order)
SELECT now(), now(), m.id, 'SUNRISE', s.display_order
FROM (VALUES ('태백산', 1),
             ('마니산', 2),
             ('인왕산', 3),
             ('아차산', 4),
             ('수락산', 5),
             ('도봉산', 6),
             ('천마산', 7),
             ('한라산', 8),
             ('지리산', 9),
             ('금정산', 10),
             ('덕유산', 11),
             ('무등산', 12),
             ('금오산', 13)) AS s(name, display_order)
         JOIN mountains m ON m.name = s.name
ON CONFLICT (mountain_id, theme) DO NOTHING;
