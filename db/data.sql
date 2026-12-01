-- ============================================================
--  campus-LAF · 演示数据（可选）
--  执行：mysql -uroot -p123456 < db/data.sql
-- ============================================================

USE campus_laf;

INSERT INTO lost_item
(title, type, category, description, location, event_time, contact_name, contact_phone, status, image_url, created_at, updated_at)
VALUES
('黑色雨伞 遗失在图书馆三楼', 'LOST', 'DAILY',
 '一把黑色长柄雨伞，伞柄有磨损痕迹，可能落在三楼自习区靠窗的位置。', '图书馆三楼自习区',
 DATE_SUB(NOW(), INTERVAL 1 DAY), '林同学', '13800001001', 'PENDING', NULL,
 DATE_SUB(NOW(), INTERVAL 20 HOUR), DATE_SUB(NOW(), INTERVAL 20 HOUR)),

('AirPods Pro 充电盒 招领', 'FOUND', 'ELECTRONICS',
 '在第二教学楼 302 教室最后一排捡到白色 AirPods Pro 充电盒，盒内无耳机，请失主描述特征认领。', '第二教学楼 302',
 DATE_SUB(NOW(), INTERVAL 2 DAY), '陈同学', '13800001002', 'PENDING', NULL,
 DATE_SUB(NOW(), INTERVAL 30 HOUR), DATE_SUB(NOW(), INTERVAL 30 HOUR)),

('校园卡（姓名：王*）', 'FOUND', 'CARD',
 '食堂一楼收餐处捡到校园卡一张，姓名首字为王，卡号后四位 8823，请到学生事务中心认领。', '一食堂一楼',
 DATE_SUB(NOW(), INTERVAL 3 HOUR), '食堂值班阿姨', '13800001003', 'PENDING', NULL,
 DATE_SUB(NOW(), INTERVAL 3 HOUR), DATE_SUB(NOW(), INTERVAL 3 HOUR)),

('钥匙串 丢失（带蓝色挂绳）', 'LOST', 'KEY',
 '三把钥匙加一个蓝色挂绳，可能掉在操场看台或体育馆更衣室附近，捡到请联系，必有重谢。', '操场看台',
 DATE_SUB(NOW(), INTERVAL 5 HOUR), '赵同学', '13800001004', 'PENDING', NULL,
 DATE_SUB(NOW(), INTERVAL 5 HOUR), DATE_SUB(NOW(), INTERVAL 5 HOUR)),

('《数据结构与算法分析》教材 招领', 'FOUND', 'BOOK',
 '图书馆四楼自习桌捡到教材一本，扉页写有姓名与班级，请到图书馆服务台领取。', '图书馆四楼',
 DATE_SUB(NOW(), INTERVAL 26 HOUR), '图书馆服务台', '13800001005', 'CLAIMED', NULL,
 DATE_SUB(NOW(), INTERVAL 26 HOUR), DATE_SUB(NOW(), INTERVAL 10 HOUR)),

('白色保温杯 遗失', 'LOST', 'DAILY',
 '500ml 白色保温杯，杯身贴有卡通贴纸，杯底有轻微磕碰，可能在实验楼 A 区。', '实验楼 A 区 401',
 DATE_SUB(NOW(), INTERVAL 2 DAY), '周同学', '13800001006', 'PENDING', NULL,
 DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY)),

('黑框眼镜（含蓝色眼镜盒）', 'FOUND', 'OTHER',
 '在篮球场边长椅捡到黑框眼镜一副，附蓝色眼镜盒，度数较高，请失主尽快联系。', '篮球场',
 DATE_SUB(NOW(), INTERVAL 4 DAY), '刘同学', '13800001007', 'PENDING', NULL,
 DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY)),

('充电宝 10000mAh 遗失', 'LOST', 'ELECTRONICS',
 '白色小米充电宝，侧面有一道划痕，带 Type-C 线，可能在图书馆一楼大厅。', '图书馆一楼大厅',
 DATE_SUB(NOW(), INTERVAL 6 DAY), '孙同学', '13800001008', 'CLOSED', NULL,
 DATE_SUB(NOW(), INTERVAL 6 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY)),

('学生证（学号 2024****23）', 'FOUND', 'CARD',
 '在三教门口捡到学生证一本，照片页有透明卡套，请本人携带身份证到保卫处领取。', '第三教学楼门口',
 DATE_SUB(NOW(), INTERVAL 8 HOUR), '保卫处', '13800001009', 'PENDING', NULL,
 DATE_SUB(NOW(), INTERVAL 8 HOUR), DATE_SUB(NOW(), INTERVAL 8 HOUR)),

('灰色围巾 遗失', 'LOST', 'CLOTHING',
 '灰色针织围巾，一端有流苏，昨天傍晚在操场跑步时不见了，天气转凉，急寻。', '操场跑道',
 DATE_SUB(NOW(), INTERVAL 12 HOUR), '吴同学', '13800001010', 'PENDING', NULL,
 DATE_SUB(NOW(), INTERVAL 12 HOUR), DATE_SUB(NOW(), INTERVAL 12 HOUR));
