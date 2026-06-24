-- 仅在菜品不存在时插入初始数据，避免覆盖已上传的图片和用户新增菜品
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 1, '红烧肉', '中餐', '热菜', 58.00, '/dishes/1.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 1);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 2, '北京烤鸭', '中餐', '热菜', 198.00, '/dishes/2.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 2);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 3, '干煸茶树菇', '中餐', '热菜', 42.00, '/dishes/3.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 3);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 4, '蜜汁排骨', '中餐', '热菜', 56.00, '/dishes/4.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 4);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 5, '海蛎煎', '中餐', '热菜', 48.00, '/dishes/5.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 5);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 6, '清炒菜心', '中餐', '热菜', 28.00, '/dishes/6.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 6);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 7, '米饭', '中餐', '主食', 6.00, '/dishes/7.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 7);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 8, '清鲜玉饺', '中餐', '主食', 36.00, '/dishes/8.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 8);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 9, '安格斯眼肉牛排', '西餐', '主菜', 268.00, '/dishes/9.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 9);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 10, '战斧牛排', '西餐', '主菜', 398.00, '/dishes/10.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 10);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 11, '澳洲西冷牛排', '西餐', '主菜', 228.00, '/dishes/11.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 11);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 12, '法式橙香鸡翅', '西餐', '主菜', 68.00, '/dishes/12.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 12);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 13, '法式苹果炖猪排', '西餐', '主菜', 78.00, '/dishes/13.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 13);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 14, '罗勒青酱意面', '西餐', '主菜', 58.00, '/dishes/14.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 14);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 15, '黑松露奶油意面', '西餐', '主菜', 88.00, '/dishes/15.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 15);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 16, '黑松露蘑菇浓汤', '西餐', '主菜', 48.00, '/dishes/16.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 16);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 17, '泰式冬阴功汤', '西餐', '主菜', 58.00, '/dishes/17.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 17);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 18, '金枪鱼果蔬沙拉', '西餐', '沙拉', 52.00, '/dishes/18.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 18);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 19, '提拉米苏', '西餐', '甜品', 42.00, '/dishes/19.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 19);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 20, '榛果巧克力圣代', '西餐', '甜品', 38.00, '/dishes/20.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 20);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 21, '伊拉苏山庄赤霞珠红葡萄酒', '西餐', '饮品', 328.00, '/dishes/21.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 21);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 22, '威士忌', '西餐', '饮品', 168.00, '/dishes/22.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 22);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 23, '拉菲', '西餐', '饮品', 1288.00, '/dishes/23.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 23);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 24, '气泡水', '西餐', '饮品', 22.00, '/dishes/24.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 24);
INSERT INTO menu_item (id, name, cuisine, category, price, image_url, available)
SELECT 25, '苏打水', '西餐', '饮品', 18.00, '/dishes/25.jpg', TRUE WHERE NOT EXISTS (SELECT 1 FROM menu_item WHERE id = 25);
