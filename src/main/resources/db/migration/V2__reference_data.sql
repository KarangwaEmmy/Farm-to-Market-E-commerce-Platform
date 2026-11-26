-- =====================================================================
-- Farm-to-Market :: Reference seed data
-- Roles, permissions, measurement units, grades, currencies,
-- product categories and crop catalogue.
-- =====================================================================

INSERT INTO roles (id, code, name, description) VALUES
    (1, 'ADMIN',  'Administrator', 'Manages the platform, users, approvals and moderation'),
    (2, 'FARMER', 'Farmer',        'Produces agricultural goods and fulfils supplier orders'),
    (3, 'BUYER',  'Buyer',         'Purchases agricultural goods from farmers');

INSERT INTO permissions (id, code, description) VALUES
    (1,  'USER_MANAGE',            'Create, update, suspend and inspect platform users'),
    (2,  'FARMER_APPROVE',         'Review and approve or reject farmer verification'),
    (3,  'CATEGORY_MANAGE',        'Create, update and deactivate product categories'),
    (4,  'PRODUCT_MANAGE',         'Create, update and deactivate standard products'),
    (5,  'LISTING_MANAGE',         'Create and maintain own product listings'),
    (6,  'LISTING_MODERATE',       'Approve, reject, suspend and feature listings'),
    (7,  'INVENTORY_MANAGE',       'Adjust own stock and inspect inventory movements'),
    (8,  'CART_MANAGE',            'Maintain own shopping cart'),
    (9,  'ORDER_PLACE',            'Checkout the cart and manage own orders'),
    (10, 'FARMER_ORDER_MANAGE',    'Process incoming supplier orders'),
    (11, 'SHIPMENT_MANAGE',        'Create shipments and update delivery tracking'),
    (12, 'REPORT_ADMIN',           'Access platform-wide reporting'),
    (13, 'REPORT_FARMER',          'Access own sales and inventory reporting'),
    (14, 'REPORT_BUYER',           'Access own purchase reporting'),
    (15, 'AUDIT_VIEW',             'Inspect the platform audit trail'),
    (16, 'FARM_MANAGE',            'Register and maintain own farms and crops'),
    (17, 'FARMER_PROFILE_MANAGE',  'Maintain own farmer profile'),
    (18, 'BUYER_PROFILE_MANAGE',   'Maintain own buyer profile'),
    (19, 'ADDRESS_MANAGE',         'Maintain own delivery addresses');

-- ADMIN
INSERT INTO role_permissions (role_id, permission_id) VALUES
    (1, 1), (1, 2), (1, 3), (1, 4), (1, 6), (1, 12), (1, 15);
-- FARMER
INSERT INTO role_permissions (role_id, permission_id) VALUES
    (2, 5), (2, 7), (2, 10), (2, 11), (2, 13), (2, 16), (2, 17);
-- BUYER
INSERT INTO role_permissions (role_id, permission_id) VALUES
    (3, 8), (3, 9), (3, 14), (3, 18), (3, 19);

INSERT INTO measurement_units (id, code, label) VALUES
    (1, 'KG',     'Kilogram'),
    (2, 'G',      'Gram'),
    (3, 'TONNE',  'Tonne'),
    (4, 'LITRE',  'Litre'),
    (5, 'PIECE',  'Piece'),
    (6, 'BAG',    'Bag'),
    (7, 'CRATE',  'Crate'),
    (8, 'BOX',    'Box'),
    (9, 'BUNCH',  'Bunch');

INSERT INTO product_grades (id, code, label, sort_order) VALUES
    (1, 'GRADE_A', 'Grade A - Premium',     1),
    (2, 'GRADE_B', 'Grade B - Standard',    2),
    (3, 'GRADE_C', 'Grade C - Processing',  3),
    (4, 'MIXED',   'Mixed Grade',           4);

INSERT INTO currencies (code, name, symbol) VALUES
    ('RWF', 'Rwandan Franc', 'FRw'),
    ('USD', 'US Dollar', '$'),
    ('EUR', 'Euro', '€'),
    ('KES', 'Kenyan Shilling', 'KSh'),
    ('UGX', 'Ugandan Shilling', 'USh');

INSERT INTO product_categories (id, parent_id, name, description) VALUES
    (1,  NULL, 'Cereals',           'Grain and cereal staples'),
    (2,  NULL, 'Vegetables',        'Fresh vegetables'),
    (3,  NULL, 'Fruits',            'Fresh fruits'),
    (4,  NULL, 'Tubers and Roots',  'Root crops and tubers'),
    (5,  NULL, 'Legumes',           'Beans, peas and pulses'),
    (6,  NULL, 'Dairy and Eggs',    'Fresh dairy products and eggs'),
    (7,  NULL, 'Coffee and Tea',    'Beverage crops'),
    (8,  NULL, 'Spices',            'Fresh and dried spices'),
    (9,  1,    'Maize',             'Maize grain'),
    (10, 1,    'Rice',              'Rice'),
    (11, 1,    'Wheat',             'Wheat'),
    (12, 2,    'Tomatoes',          'Fresh tomatoes'),
    (13, 2,    'Carrots',           'Fresh carrots'),
    (14, 2,    'Cabbage',           'Fresh cabbage'),
    (15, 2,    'Onions',            'Fresh onions'),
    (16, 2,    'Leafy Greens',      'Dark leafy vegetables'),
    (17, 3,    'Avocados',          'Avocados'),
    (18, 3,    'Bananas',           'Bananas'),
    (19, 3,    'Pineapples',        'Pineapples'),
    (20, 3,    'Mangoes',           'Mangoes'),
    (21, 4,    'Irish Potatoes',    'Irish potatoes'),
    (22, 4,    'Sweet Potatoes',    'Sweet potatoes'),
    (23, 5,    'Beans',             'Dry beans'),
    (24, 5,    'Peas',              'Peas'),
    (25, 6,    'Milk',              'Fresh milk'),
    (26, 6,    'Eggs',              'Farmed eggs'),
    (27, 7,    'Coffee',            'Green and roasted coffee'),
    (28, 7,    'Tea',               'Tea leaves'),
    (29, 8,    'Chilli',            'Chilli peppers'),
    (30, 8,    'Ginger',            'Ginger');

INSERT INTO crops (id, name, description) VALUES
    (1,  'Maize',          'Zea mays - staple cereal'),
    (2,  'Rice',           'Paddy and irrigated rice'),
    (3,  'Wheat',          'Wheat grain'),
    (4,  'Tomato',         'Fresh market tomatoes'),
    (5,  'Carrot',         'Orange root vegetable'),
    (6,  'Cabbage',        'Head cabbage'),
    (7,  'Onion',          'Bulb onion'),
    (8,  'Avocado',        'Hass and Fuerte avocado'),
    (9,  'Banana',         'Cooking and dessert bananas'),
    (10, 'Pineapple',      'Sweet pineapple'),
    (11, 'Mango',          'Mango'),
    (12, 'Irish Potato',   'Irish potato'),
    (13, 'Sweet Potato',   'Sweet potato'),
    (14, 'Bean',           'Dry bean'),
    (15, 'Pea',            'Garden pea'),
    (16, 'Coffee',         'Arabica and Robusta coffee'),
    (17, 'Tea',            'Tea bush'),
    (18, 'Chilli',         'Chilli pepper'),
    (19, 'Ginger',         'Ginger rhizome');

INSERT INTO crop_varieties (crop_id, name, description) VALUES
    (1,  'Hybrid maize',    'High-yield hybrid variety'),
    (1,  'Local maize',     'Traditional open-pollinated variety'),
    (4,  'Roma',            'Firm plum tomato for market and sauce'),
    (4,  'Cherry',          'Small sweet cherry tomato'),
    (6,  'Gloria',          'Compact head cabbage'),
    (8,  'Hass',            'Creamy Hass avocado'),
    (8,  'Fuerte',          'Classic Fuerte avocado'),
    (9,  'Cavendish',       'Dessert banana'),
    (12, 'Kinigi',          'Popular local Irish potato variety'),
    (12, 'Kirundo',         'Early maturing Irish potato variety'),
    (14, 'Climbing bean',   'Climbing bean variety'),
    (16, 'Bourbon',         'Specialty Arabica variety'),
    (16, 'Robusta',         'Robusta coffee variety'),
    (17, 'Assam',           'Tea variety');

SELECT setval(pg_get_serial_sequence('roles', 'id'), 10, true);
SELECT setval(pg_get_serial_sequence('permissions', 'id'), 50, true);
SELECT setval(pg_get_serial_sequence('measurement_units', 'id'), 20, true);
SELECT setval(pg_get_serial_sequence('product_grades', 'id'), 10, true);
SELECT setval(pg_get_serial_sequence('product_categories', 'id'), 100, true);
SELECT setval(pg_get_serial_sequence('crops', 'id'), 100, true);
SELECT setval(pg_get_serial_sequence('crop_varieties', 'id'), 100, true);
