-- ============================================================================
-- CampusPrint - Initial Seed Data for Production MySQL 8
-- ============================================================================

USE campusprint;

INSERT INTO print_shops (shop_code, shop_name, location, contact_email, active)
VALUES ('MAIN-BLOCK', 'Central Campus Print Shop', 'Ground Floor, Academic Block A', 'printshop@campus.edu', TRUE)
ON DUPLICATE KEY UPDATE shop_name = VALUES(shop_name);

INSERT INTO printing_price_config (
    print_shop_id,
    bw_single_side_rate,
    bw_double_side_rate,
    color_single_side_rate,
    color_double_side_rate,
    a3_multiplier,
    spiral_binding_fee,
    stapling_fee,
    updated_by
)
SELECT id, 1.50, 2.50, 5.00, 9.00, 2.00, 25.00, 5.00, 'system-seed'
FROM print_shops
WHERE shop_code = 'MAIN-BLOCK'
ON DUPLICATE KEY UPDATE updated_by = VALUES(updated_by);

-- Default Admin Account (Password: Admin@123 - change immediately in production!)
-- BCrypt hash generated with strength 10
INSERT INTO admins (full_name, email, password_hash, staff_id, print_shop_id, active)
SELECT 'Campus Print Administrator',
       'admin@campus.edu',
       '$2a$10$8K1p/a0dL1LXMIgoEDFrwOfMQ1Q7M4k7aG2wM2h9Q8YHqL3cKz7eG',
       'STAFF-001',
       id,
       TRUE
FROM print_shops
WHERE shop_code = 'MAIN-BLOCK'
ON DUPLICATE KEY UPDATE email = VALUES(email);
