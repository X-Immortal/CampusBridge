SET NAMES utf8mb4;
START TRANSACTION;
SET @seed_time=NOW();

UPDATE conversations SET last_message_id=NULL WHERE last_message_id IS NOT NULL;
UPDATE posts SET pinned_reply_id=NULL WHERE pinned_reply_id IS NOT NULL;
DELETE FROM notifications;
DELETE FROM user_blocks;
DELETE FROM user_follows;
DELETE FROM conversation_participants;
DELETE FROM messages;
DELETE FROM conversations;
DELETE FROM reports;
DELETE FROM moderation_decisions;
DELETE FROM content_review_tickets;
DELETE FROM reviews;
DELETE FROM task_histories;
DELETE FROM task_negotiations;
DELETE FROM task_dispute_files;
DELETE FROM task_disputes;
DELETE FROM completion_proof_files;
DELETE FROM completion_proofs;
DELETE FROM task_drafts;
DELETE FROM task_applications;
DELETE FROM tasks;
DELETE FROM post_interactions;
UPDATE replies SET parent_reply_id=NULL, root_reply_id=NULL
WHERE parent_reply_id IS NOT NULL OR root_reply_id IS NOT NULL;
DELETE FROM replies;
DELETE FROM post_files;
DELETE FROM post_tags;
DELETE FROM posts;
DELETE FROM point_transactions;
DELETE FROM payment_orders;
DELETE FROM point_check_ins;
DELETE FROM point_accounts;
DELETE FROM campus_verifications;
DELETE FROM user_profiles;
DELETE FROM files;
DELETE FROM users;

-- 以下均为虚构账号，统一演示密码为 password。
SET @password_hash='$2b$10$rk2W6GF1sjrBYVCSl68JzeATmqgVqs0ncTQvF2n3HKPdW3s42ln42';

INSERT INTO users(id,email,password_hash,role) VALUES
  (1, 'admin@campusbridge.test', @password_hash, 'ADMIN'),
  (2, 'chenyue@campusbridge.test', @password_hash, 'USER'),
  (3, 'liangfan@campusbridge.test', @password_hash, 'USER'),
  (4, 'sunqi@campusbridge.test', @password_hash, 'USER'),
  (5, 'zhouting@campusbridge.test', @password_hash, 'USER'),
  (6, 'wanghao@campusbridge.test', @password_hash, 'USER'),
  (7, 'lujia@campusbridge.test', @password_hash, 'USER'),
  (8, 'helin@campusbridge.test', @password_hash, 'USER'),
  (9, 'gaoyuan@campusbridge.test', @password_hash, 'USER'),
  (10, 'pengxin@campusbridge.test', @password_hash, 'USER'),
  (11, 'tangyi@campusbridge.test', @password_hash, 'USER'),
  (12, 'xuyun@campusbridge.test', @password_hash, 'USER'),
  (13, 'shaoan@campusbridge.test', @password_hash, 'USER'),
  (14, 'qiaonan@campusbridge.test', @password_hash, 'USER'),
  (15, 'duzhe@campusbridge.test', @password_hash, 'USER'),
  (16, 'fuying@campusbridge.test', @password_hash, 'USER'),
  (17, 'renke@campusbridge.test', @password_hash, 'USER'),
  (18, 'maomao@campusbridge.test', @password_hash, 'USER'),
  (19, 'yexin@campusbridge.test', @password_hash, 'USER'),
  (20, 'linmo@campusbridge.test', @password_hash, 'USER'),
  (21, 'songran@campusbridge.test', @password_hash, 'USER'),
  (22, 'jiangnan@campusbridge.test', @password_hash, 'USER'),
  (23, 'taole@campusbridge.test', @password_hash, 'USER'),
  (24, 'guwen@campusbridge.test', @password_hash, 'USER'),
  (25, 'luchen@campusbridge.test', @password_hash, 'USER'),
  (26, 'xieyu@campusbridge.test', @password_hash, 'USER'),
  (27, 'yiran@campusbridge.test', @password_hash, 'USER'),
  (28, 'caixi@campusbridge.test', @password_hash, 'USER'),
  (29, 'qimu@campusbridge.test', @password_hash, 'USER'),
  (30, 'anran@campusbridge.test', @password_hash, 'USER');

INSERT INTO users(id,email,password_hash,role) VALUES
  (31,'jiangzhixia@campusbridge.test',@password_hash,'USER'),
  (32,'xuchang@campusbridge.test',@password_hash,'USER'),
  (33,'chengxiaoman@campusbridge.test',@password_hash,'USER'),
  (34,'linye@campusbridge.test',@password_hash,'USER'),
  (35,'linlin@campusbridge.test',@password_hash,'USER'),
  (36,'chenxi@campusbridge.test',@password_hash,'USER'),
  (37,'chenran@campusbridge.test',@password_hash,'USER'),
  (38,'gaohe@campusbridge.test',@password_hash,'USER'),
  (39,'littlefish@campusbridge.test',@password_hash,'USER'),
  (40,'xiaolu@campusbridge.test',@password_hash,'USER'),
  (41,'jiangwan@campusbridge.test',@password_hash,'USER'),
  (42,'moon@campusbridge.test',@password_hash,'USER'),
  (43,'wind@campusbridge.test',@password_hash,'USER'),
  (44,'leaf@campusbridge.test',@password_hash,'USER');

UPDATE users SET created_at=@seed_time - INTERVAL (35 + MOD(id*7,23)) DAY;

INSERT INTO user_follows(follower_id,followee_id,created_at) VALUES
  (2,3,@seed_time - INTERVAL 6 DAY),
  (3,2,@seed_time - INTERVAL 5 DAY),
  (4,2,@seed_time - INTERVAL 4 DAY),
  (5,2,@seed_time - INTERVAL 8 HOUR),
  (2,5,@seed_time - INTERVAL 6 HOUR),
  (27,3,@seed_time - INTERVAL 2 HOUR),
  (9,2,@seed_time - INTERVAL 12 DAY),
  (9,3,@seed_time - INTERVAL 9 DAY),
  (9,5,@seed_time - INTERVAL 7 DAY),
  (9,10,@seed_time - INTERVAL 5 DAY),
  (9,12,@seed_time - INTERVAL 3 DAY),
  (9,17,@seed_time - INTERVAL 26 HOUR),
  (9,19,@seed_time - INTERVAL 20 HOUR),
  (2,9,@seed_time - INTERVAL 12 DAY),
  (5,9,@seed_time - INTERVAL 7 DAY),
  (17,9,@seed_time - INTERVAL 26 HOUR);

INSERT INTO user_follows(follower_id,followee_id,created_at) VALUES
  (2,10,@seed_time - INTERVAL 36 HOUR),
  (2,12,@seed_time - INTERVAL 83 HOUR),
  (2,19,@seed_time - INTERVAL 130 HOUR),
  (2,31,@seed_time - INTERVAL 177 HOUR),
  (3,13,@seed_time - INTERVAL 224 HOUR),
  (3,17,@seed_time - INTERVAL 271 HOUR),
  (3,22,@seed_time - INTERVAL 318 HOUR),
  (4,5,@seed_time - INTERVAL 365 HOUR),
  (4,14,@seed_time - INTERVAL 412 HOUR),
  (5,19,@seed_time - INTERVAL 459 HOUR),
  (5,25,@seed_time - INTERVAL 506 HOUR),
  (5,31,@seed_time - INTERVAL 74 HOUR),
  (6,9,@seed_time - INTERVAL 121 HOUR),
  (6,26,@seed_time - INTERVAL 168 HOUR),
  (7,8,@seed_time - INTERVAL 215 HOUR),
  (8,31,@seed_time - INTERVAL 262 HOUR),
  (10,2,@seed_time - INTERVAL 309 HOUR),
  (10,12,@seed_time - INTERVAL 356 HOUR),
  (12,10,@seed_time - INTERVAL 403 HOUR),
  (13,3,@seed_time - INTERVAL 450 HOUR),
  (13,34,@seed_time - INTERVAL 497 HOUR),
  (14,18,@seed_time - INTERVAL 65 HOUR),
  (15,6,@seed_time - INTERVAL 112 HOUR),
  (17,3,@seed_time - INTERVAL 159 HOUR),
  (17,31,@seed_time - INTERVAL 206 HOUR),
  (18,14,@seed_time - INTERVAL 253 HOUR),
  (19,5,@seed_time - INTERVAL 300 HOUR),
  (19,25,@seed_time - INTERVAL 347 HOUR),
  (20,10,@seed_time - INTERVAL 394 HOUR),
  (20,31,@seed_time - INTERVAL 441 HOUR),
  (21,5,@seed_time - INTERVAL 488 HOUR),
  (21,13,@seed_time - INTERVAL 56 HOUR),
  (22,3,@seed_time - INTERVAL 103 HOUR),
  (22,13,@seed_time - INTERVAL 150 HOUR),
  (23,2,@seed_time - INTERVAL 197 HOUR),
  (24,33,@seed_time - INTERVAL 244 HOUR),
  (25,5,@seed_time - INTERVAL 291 HOUR),
  (26,9,@seed_time - INTERVAL 338 HOUR),
  (31,5,@seed_time - INTERVAL 385 HOUR),
  (31,33,@seed_time - INTERVAL 432 HOUR),
  (31,38,@seed_time - INTERVAL 479 HOUR),
  (32,34,@seed_time - INTERVAL 47 HOUR),
  (32,26,@seed_time - INTERVAL 94 HOUR),
  (33,31,@seed_time - INTERVAL 141 HOUR),
  (34,32,@seed_time - INTERVAL 188 HOUR),
  (35,2,@seed_time - INTERVAL 235 HOUR),
  (36,21,@seed_time - INTERVAL 282 HOUR),
  (37,31,@seed_time - INTERVAL 329 HOUR),
  (38,31,@seed_time - INTERVAL 376 HOUR),
  (39,19,@seed_time - INTERVAL 423 HOUR),
  (40,9,@seed_time - INTERVAL 470 HOUR),
  (41,8,@seed_time - INTERVAL 38 HOUR),
  (42,33,@seed_time - INTERVAL 85 HOUR),
  (43,6,@seed_time - INTERVAL 132 HOUR),
  (44,14,@seed_time - INTERVAL 179 HOUR);

INSERT INTO user_profiles(user_id,nickname,campus,college,bio,interest_tags,skill_tags) VALUES
  (1, '平台管理员', '仙林', '软件学院', '校园认证和举报处理', JSON_ARRAY('治理', '审核'), JSON_ARRAY('协调', '值班')),
  (2, '陈月', '仙林', '软件学院', '杜厦三楼常驻 / 软工在读', JSON_ARRAY('跑腿', '摄影'), JSON_ARRAY('前端', '文档')),
  (3, '梁帆', '仙林', '计算机学院', '修电脑看缘分，修完一般会多两颗螺丝', JSON_ARRAY('技术', '二手'), JSON_ARRAY('Linux', '算法')),
  (4, '77不早八', '鼓楼', '商学院', '鼓楼 / 校车末班车常客', JSON_ARRAY('代办', '表格'), JSON_ARRAY('Excel', '沟通')),
  (5, '周婷', '仙林', '新闻传播学院', '校报摄影。要原图说下场次和衣服颜色就好', JSON_ARRAY('活动', '写作'), JSON_ARRAY('摄影', '宣传')),
  (6, '空心三不沾', '仙林', '物理学院', '', JSON_ARRAY('快递', '实验'), JSON_ARRAY('搬运', '整理')),
  (7, '睡到交班', '鼓楼', '医学院', '见习中 回得慢', JSON_ARRAY('医疗', '跑腿'), JSON_ARRAY('耐心', '执行')),
  (8, 'Hélo', '仙林', '外国语学院', '想去看悲惨世界😭', JSON_ARRAY('英语', '法语'), JSON_ARRAY('口语', '翻译')),
  (9, '高远', '仙林', '地理与海洋科学学院', '仙林骑车通勤 车筐可带货', JSON_ARRAY('骑行', '地图'), JSON_ARRAY('跑腿', '导航')),
  (10, 'penny', '仙林', '文学院', '二手书长期收。人文社老版优先', JSON_ARRAY('二手书', '课程'), JSON_ARRAY('整理', '答疑')),
  (11, '小唐', '鼓楼', '法学院', '', JSON_ARRAY('办事', '咨询'), JSON_ARRAY('法条检索', '沟通')),
  (12, '云吞不加葱', '仙林', '环境学院', '摆摊、种花、捡纸箱', JSON_ARRAY('社团', '公益'), JSON_ARRAY('组织', '提醒')),
  (13, '烙铁借我一下', '仙林', '工程管理学院', '工具借出去三个月了还没回来', JSON_ARRAY('工具', '维修'), JSON_ARRAY('焊接', '安装')),
  (14, '乔楠', '鼓楼', '历史学院', '在收南园老照片', JSON_ARRAY('讲座', '二手'), JSON_ARRAY('沟通', '记录')),
  (15, 'ker', '仙林', '数学学院', '数学系，网球课挣扎中', JSON_ARRAY('数学', '答疑'), JSON_ARRAY('高数', '线代')),
  (16, 'fufu', '仙林', '化学化工学院', '周四全天实验', JSON_ARRAY('实验', '代拿'), JSON_ARRAY('细致', '协作')),
  (17, 'rk', '仙林', '人工智能学院', '研一｜视觉｜吉他水平止步于F和弦', JSON_ARRAY('脚本', 'Linux'), JSON_ARRAY('Python', '部署')),
  (18, '漏勺', '鼓楼', '社会学院', '最近每天都在听自己录音，救命', JSON_ARRAY('问卷', '访谈'), JSON_ARRAY('采访', '整理')),
  (19, '叶欣', '仙林', '生命科学学院', '早起看鸟，晚上整理照片。刚学会分辨白头鹎和乌头翁。', JSON_ARRAY('早起', '实验'), JSON_ARRAY('守时', '细心')),
  (20, '林墨', '仙林', '哲学系', '', JSON_ARRAY('讲座', '阅读'), JSON_ARRAY('记录', '交流')),
  (21, '赶图中…', '鼓楼', '建筑与城市规划学院', '求一张不粘胶的切割垫', JSON_ARRAY('打印', '模型'), JSON_ARRAY('排版', '采购')),
  (22, '楠', '仙林', '电子科学与工程学院', '键盘，有线耳机，电子垃圾', JSON_ARRAY('硬件', '元件'), JSON_ARRAY('焊接', '调试')),
  (23, '再学五分钟', '仙林', '教育研究院', '', JSON_ARRAY('自习', '复习'), JSON_ARRAY('组织', '提醒')),
  (24, '雯🌷', '鼓楼', '国际关系学院', '交换中，有事站内留言', JSON_ARRAY('国际生', '咨询'), JSON_ARRAY('英文邮件', '沟通')),
  (25, '陆宸', '仙林', '天文与空间科学学院', '天文社。看云比看星星多', JSON_ARRAY('夜跑', '急单'), JSON_ARRAY('守时', '搬运')),
  (26, '谢雨', '仙林', '管理学院', '5k pb 24:38', JSON_ARRAY('资料', '代办'), JSON_ARRAY('表格', '归档')),
  (27, '依然', '仙林', '软件学院', '大一 / 在认路了', JSON_ARRAY('新生', '问路'), JSON_ARRAY('沟通', '记录')),
  (28, 'cy', '鼓楼', '商学院', '鼓楼蹲一个饭搭子', JSON_ARRAY('表格', '学习'), JSON_ARRAY('整理', '执行')),
  (29, '齐木', '仙林', '信息管理学院', '', JSON_ARRAY('二手', '咨询'), JSON_ARRAY('检索', '写作')),
  (30, '安安', '鼓楼', '文学院', '收散文集', JSON_ARRAY('讲座', '书单'), JSON_ARRAY('校对', '记录'));

INSERT INTO user_profiles(user_id,nickname,campus,college,bio,interest_tags,skill_tags) VALUES
  (31,'江知夏','浦口','艺术学院','把排练室的旧唱片挨个听一遍。',JSON_ARRAY('黑胶','乐队'),JSON_ARRAY('贝斯','录音')),
  (32,'徐畅','苏州','智能科学与技术学院','喜欢跑步，刚刚熬过第一个十公里。',JSON_ARRAY('夜跑','桌游'),JSON_ARRAY('Python','配速')),
  (33,'程小满','浦口','传媒学院','爱做饭也爱拍照，最近在攒一本宿舍食谱。',JSON_ARRAY('美食','摄影'),JSON_ARRAY('烘焙','修图')),
  (34,'LY','苏州','集成电路学院','苏州，篮球群缺人可以喊我',JSON_ARRAY('球类','手工'),JSON_ARRAY('焊接','木工')),
  (35,'林林不迟到','仙林','文学院','猫毛过敏的云养猫选手。',JSON_ARRAY('猫','推理'),JSON_ARRAY()),
  (36,'陈小希','鼓楼','建筑学院','常年缺切割垫。',JSON_ARRAY('模型'),JSON_ARRAY('素描')),
  (37,'陈然','苏州','数学学院','',JSON_ARRAY('音乐'),JSON_ARRAY()),
  (38,'禾禾','浦口','艺术学院','练琴打卡中',JSON_ARRAY('钢琴'),JSON_ARRAY('视唱')),
  (39,'小鱼干','仙林','生命科学学院','今天在湖边看到了翠鸟！',JSON_ARRAY('观鸟','徒步'),JSON_ARRAY('剪辑')),
  (40,'陆小路','鼓楼','医学院','',JSON_ARRAY('骑行'),JSON_ARRAY()),
  (41,'晚','仙林','外国语学院','法语听力全靠猜',JSON_ARRAY('电影','法语'),JSON_ARRAY('翻译')),
  (42,'月亮打烊了','苏州','软件学院','咖啡因减量中。',JSON_ARRAY('咖啡'),JSON_ARRAY('手冲')),
  (43,'风穿过看台','仙林','教育学院','',JSON_ARRAY('足球'),JSON_ARRAY()),
  (44,'叶子','浦口','传媒学院','社刊美编，最近收过刊',JSON_ARRAY('拼贴'),JSON_ARRAY('排版'));

INSERT INTO files(id,uploader_id,purpose,relative_path,file_name,content_type,size) VALUES
  (1,1,'VERIFICATION','demo/sample-1.png','sample-1.png','image/png',2340),
  (2,2,'VERIFICATION','demo/sample-2.png','sample-2.png','image/png',2349),
  (3,3,'VERIFICATION','demo/sample-3.png','sample-3.png','image/png',2348),
  (4,4,'VERIFICATION','demo/sample-4.png','sample-4.png','image/png',2340),
  (5,5,'VERIFICATION','demo/sample-5.png','sample-5.png','image/png',2336),
  (6,6,'VERIFICATION','demo/sample-6.png','sample-6.png','image/png',2348),
  (7,7,'VERIFICATION','demo/sample-7.png','sample-7.png','image/png',2339),
  (8,8,'VERIFICATION','demo/sample-8.png','sample-8.png','image/png',2349),
  (9,9,'VERIFICATION','demo/sample-9.png','sample-9.png','image/png',2357),
  (10,10,'VERIFICATION','demo/sample-10.png','sample-10.png','image/png',2357),
  (11,11,'VERIFICATION','demo/sample-11.png','sample-11.png','image/png',2351),
  (12,12,'VERIFICATION','demo/sample-12.png','sample-12.png','image/png',2367),
  (13,13,'VERIFICATION','demo/sample-13.png','sample-13.png','image/png',2363),
  (14,14,'VERIFICATION','demo/sample-14.png','sample-14.png','image/png',2359),
  (15,15,'VERIFICATION','demo/sample-15.png','sample-15.png','image/png',2359),
  (16,16,'VERIFICATION','demo/sample-16.png','sample-16.png','image/png',2365),
  (17,17,'VERIFICATION','demo/sample-17.png','sample-17.png','image/png',2362),
  (18,18,'VERIFICATION','demo/sample-18.png','sample-18.png','image/png',2364),
  (19,19,'VERIFICATION','demo/sample-19.png','sample-19.png','image/png',2368),
  (20,20,'VERIFICATION','demo/sample-20.png','sample-20.png','image/png',2363),
  (21,21,'VERIFICATION','demo/sample-21.png','sample-21.png','image/png',2360),
  (22,22,'VERIFICATION','demo/sample-22.png','sample-22.png','image/png',2361),
  (23,23,'VERIFICATION','demo/sample-23.png','sample-23.png','image/png',2366),
  (24,24,'VERIFICATION','demo/sample-24.png','sample-24.png','image/png',2362),
  (25,25,'VERIFICATION','demo/sample-25.png','sample-25.png','image/png',2366),
  (26,26,'VERIFICATION','demo/sample-26.png','sample-26.png','image/png',2368),
  (27,27,'VERIFICATION','demo/sample-27.png','sample-27.png','image/png',2362),
  (28,28,'VERIFICATION','demo/sample-28.png','sample-28.png','image/png',2369),
  (30,3,'COMPLETION_PROOF','demo/exhibit-handoff-list.png','exhibit-handoff-list.png','image/png',46548),
  (31,3,'DISPUTE_EVIDENCE','demo/classroom-request-copy.png','classroom-request-copy.png','image/png',44575),
  (32,3,'MESSAGE','demo/exhibit-delivery-slip.png','exhibit-delivery-slip.png','image/png',41639),
  (34,2,'POST','demo/library-outlets.png','library-outlets.png','image/png',29867);

INSERT INTO files(id,uploader_id,purpose,relative_path,file_name,content_type,size,created_at) VALUES
  (36,31,'VERIFICATION','demo/sample-29.png','sample-29.png','image/png',2325,@seed_time - INTERVAL 720 HOUR),
  (37,32,'VERIFICATION','demo/sample-30.png','sample-30.png','image/png',2307,@seed_time - INTERVAL 720 HOUR),
  (38,33,'VERIFICATION','demo/sample-31.png','sample-31.png','image/png',2317,@seed_time - INTERVAL 720 HOUR),
  (39,34,'VERIFICATION','demo/sample-32.png','sample-32.png','image/png',2421,@seed_time - INTERVAL 720 HOUR),
  (40,2,'AVATAR','demo/pexels-156934.jpg','pexels-156934.jpg','image/jpeg',6876,@seed_time - INTERVAL 673 HOUR),
  (41,3,'AVATAR','demo/pexels-2115257.jpg','pexels-2115257.jpg','image/jpeg',8731,@seed_time - INTERVAL 673 HOUR),
  (42,4,'AVATAR','demo/pexels-1831234.jpg','pexels-1831234.jpg','image/jpeg',1978,@seed_time - INTERVAL 673 HOUR),
  (43,5,'AVATAR','demo/pexels-274973.jpg','pexels-274973.jpg','image/jpeg',3874,@seed_time - INTERVAL 673 HOUR),
  (44,6,'AVATAR','demo/pexels-2253275.jpg','pexels-2253275.jpg','image/jpeg',7692,@seed_time - INTERVAL 673 HOUR),
  (45,7,'AVATAR','demo/pexels-736230.jpg','pexels-736230.jpg','image/jpeg',10812,@seed_time - INTERVAL 673 HOUR),
  (46,8,'AVATAR','demo/pexels-164936.jpg','pexels-164936.jpg','image/jpeg',17232,@seed_time - INTERVAL 673 HOUR),
  (47,9,'AVATAR','demo/pexels-207779.jpg','pexels-207779.jpg','image/jpeg',3460,@seed_time - INTERVAL 673 HOUR),
  (48,10,'AVATAR','demo/pexels-46274.jpg','pexels-46274.jpg','image/jpeg',6213,@seed_time - INTERVAL 673 HOUR),
  (49,11,'AVATAR','demo/pexels-1366919.jpg','pexels-1366919.jpg','image/jpeg',16284,@seed_time - INTERVAL 673 HOUR),
  (50,12,'AVATAR','demo/pexels-1407305.jpg','pexels-1407305.jpg','image/jpeg',18821,@seed_time - INTERVAL 673 HOUR),
  (51,13,'AVATAR','demo/pexels-1276553.jpg','pexels-1276553.jpg','image/jpeg',8246,@seed_time - INTERVAL 673 HOUR),
  (52,14,'AVATAR','demo/pexels-374574.jpg','pexels-374574.jpg','image/jpeg',12327,@seed_time - INTERVAL 673 HOUR),
  (53,15,'AVATAR','demo/pexels-1005644.jpg','pexels-1005644.jpg','image/jpeg',17847,@seed_time - INTERVAL 673 HOUR),
  (54,17,'AVATAR','demo/pexels-617278.jpg','pexels-617278.jpg','image/jpeg',5811,@seed_time - INTERVAL 673 HOUR),
  (55,18,'AVATAR','demo/pexels-1269968.jpg','pexels-1269968.jpg','image/jpeg',12535,@seed_time - INTERVAL 673 HOUR),
  (56,19,'AVATAR','demo/pexels-462118.jpg','pexels-462118.jpg','image/jpeg',8771,@seed_time - INTERVAL 673 HOUR),
  (57,20,'AVATAR','demo/pexels-1631677.jpg','pexels-1631677.jpg','image/jpeg',3586,@seed_time - INTERVAL 673 HOUR),
  (58,21,'AVATAR','demo/pexels-963278.jpg','pexels-963278.jpg','image/jpeg',9552,@seed_time - INTERVAL 673 HOUR),
  (59,22,'AVATAR','demo/pexels-270288.jpg','pexels-270288.jpg','image/jpeg',3770,@seed_time - INTERVAL 673 HOUR),
  (60,23,'AVATAR','demo/pexels-225406.jpg','pexels-225406.jpg','image/jpeg',6383,@seed_time - INTERVAL 673 HOUR),
  (61,24,'AVATAR','demo/pexels-1108099.jpg','pexels-1108099.jpg','image/jpeg',7467,@seed_time - INTERVAL 673 HOUR),
  (62,25,'AVATAR','demo/pexels-110854.jpg','pexels-110854.jpg','image/jpeg',5861,@seed_time - INTERVAL 673 HOUR),
  (63,26,'AVATAR','demo/pexels-931168.jpg','pexels-931168.jpg','image/jpeg',19882,@seed_time - INTERVAL 673 HOUR),
  (64,27,'AVATAR','demo/pexels-1172064.jpg','pexels-1172064.jpg','image/jpeg',24320,@seed_time - INTERVAL 673 HOUR),
  (65,29,'AVATAR','demo/pexels-320014.jpg','pexels-320014.jpg','image/jpeg',9797,@seed_time - INTERVAL 673 HOUR),
  (66,2,'POST','demo/pexels-1543793.jpg','pexels-1543793.jpg','image/jpeg',35619,@seed_time - INTERVAL 20 MINUTE),
  (67,33,'POST','demo/pexels-2347311.jpg','pexels-2347311.jpg','image/jpeg',133214,@seed_time - INTERVAL 55 MINUTE),
  (68,5,'POST','demo/pexels-1752757.jpg','pexels-1752757.jpg','image/jpeg',52996,@seed_time - INTERVAL 119 MINUTE),
  (69,5,'POST','demo/pexels-358042.jpg','pexels-358042.jpg','image/jpeg',165710,@seed_time - INTERVAL 119 MINUTE),
  (70,25,'POST','demo/pexels-1169754.jpg','pexels-1169754.jpg','image/jpeg',135408,@seed_time - INTERVAL 248 MINUTE),
  (71,25,'POST','demo/pexels-924824.jpg','pexels-924824.jpg','image/jpeg',54364,@seed_time - INTERVAL 248 MINUTE),
  (72,25,'POST','demo/pexels-355465.jpg','pexels-355465.jpg','image/jpeg',83620,@seed_time - INTERVAL 248 MINUTE),
  (74,12,'POST','demo/pexels-1370295.jpg','pexels-1370295.jpg','image/jpeg',175226,@seed_time - INTERVAL 509 MINUTE),
  (75,12,'POST','demo/pexels-256455.jpg','pexels-256455.jpg','image/jpeg',162861,@seed_time - INTERVAL 509 MINUTE),
  (76,12,'POST','demo/pexels-2908984.jpg','pexels-2908984.jpg','image/jpeg',121438,@seed_time - INTERVAL 509 MINUTE),
  (77,12,'POST','demo/pexels-3747468.jpg','pexels-3747468.jpg','image/jpeg',83472,@seed_time - INTERVAL 509 MINUTE),
  (81,31,'POST','demo/pexels-164860.jpg','pexels-164860.jpg','image/jpeg',62869,@seed_time - INTERVAL 1178 MINUTE),
  (83,3,'POST','demo/pexels-2582937.jpg','pexels-2582937.jpg','image/jpeg',203928,@seed_time - INTERVAL 1702 MINUTE),
  (84,8,'POST','demo/pexels-1587927.jpg','pexels-1587927.jpg','image/jpeg',31502,@seed_time - INTERVAL 2052 MINUTE),
  (87,15,'POST','demo/pexels-209977.jpg','pexels-209977.jpg','image/jpeg',174703,@seed_time - INTERVAL 2967 MINUTE),
  (90,24,'POST','demo/pexels-931177.jpg','pexels-931177.jpg','image/jpeg',309482,@seed_time - INTERVAL 4799 MINUTE),
  (91,24,'POST','demo/pexels-3910065.jpg','pexels-3910065.jpg','image/jpeg',117779,@seed_time - INTERVAL 4799 MINUTE),
  (93,26,'POST','demo/pexels-459225.jpg','pexels-459225.jpg','image/jpeg',70377,@seed_time - INTERVAL 6023 MINUTE),
  (94,26,'POST','demo/pexels-2217365.jpg','pexels-2217365.jpg','image/jpeg',401903,@seed_time - INTERVAL 6023 MINUTE),
  (95,26,'POST','demo/pexels-1064162.jpg','pexels-1064162.jpg','image/jpeg',128823,@seed_time - INTERVAL 6023 MINUTE),
  (104,11,'POST','demo/pexels-258395.jpg','pexels-258395.jpg','image/jpeg',81508,@seed_time - INTERVAL 15401 MINUTE),
  (108,5,'POST','demo/pexels-110501.jpg','pexels-110501.jpg','image/jpeg',48083,@seed_time - INTERVAL 21531 MINUTE),
  (110,2,'POST','demo/pexels-733857.jpg','pexels-733857.jpg','image/jpeg',42147,@seed_time - INTERVAL 24014 MINUTE);

UPDATE user_profiles p JOIN files f ON p.user_id=f.uploader_id AND f.purpose='AVATAR'
SET p.avatar_file_id=f.id;

INSERT INTO campus_verifications(id,user_id,real_name_cipher,student_number_cipher,student_number_hash,school,department,evidence_file_id,status,reviewer_id,reviewed_at) VALUES
  (1, 1, 'wVKMBKooMiSL4swgnhmq6Co2niPh5-DPE0577KDF71m0ymtFPoBJOUw', 'ZdYkDwQVv6PwgkonEmdimCyOnd83q3tiljPA2nToM_D68SssgdE', 'c5af579d65ace46299f4e376fcca2a44d04d9123f0cf5a80fc7763d5d9bc5ecd', '示例大学', '软件学院', 1, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (2, 2, 'gw1u6j_hEDWgscixL8oChUyS_ODSkic_TQ_FpJryjTSyeftn2cNemrg', '8qrTEGUmUfZbMGNqLdJiaQlumrba7ln7FaqIFSE5LG3X1Zqo6sk', '1f0f8d49e6c31fa420e17d98b65388d912db78069ebe38bc67f1b217c2800024', '示例大学', '软件学院', 2, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (3, 3, 'J2yIyBzafHV9cdEx1Ib-7OARMz0aSHe3WSid0ZkWE6nx-TFb7wBfso4', 'Yd6jSqGKUS_Aot-u9EfigH70Zrp_khuMJjU5fNG1nupdxwaVGCY', 'e5e73cfea28df2c8a8cca28b818b0ca8558054cc3d4307b883da5a9607dc3584', '示例大学', '计算机学院', 3, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (4, 4, 'eI1GqoWWTZza-YfTzmgxDPT4RFph4bXL411vD9FjJE97-gwvvKxD-gw', 'D-Dv5_a0VHWpVH6e5w_JS5poW7FdgQJoNV0G43p1sDBIUyn0we8', 'b16b92d0bf8b611c195bd42bc1688affce2ff737fad443fe7b5616ebcc8cf26b', '示例大学', '商学院', 4, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (5, 5, 'SJEoj-8cz23j5obRhg_Cogj5VnYGIv41KthLKSHTYg1iidXZh5Ukf2A', 'vkWJDqDYS44YOOvWcSorkNb3ogJRFP-Kt_vAGuYcm_xsTv5dCco', 'e12fdff6ea4a01917119d0997071336a0c7d73e3fa6b6b1fbbaf4cb9eaa308dd', '示例大学', '新闻传播学院', 5, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (6, 6, 'm5Qq2CkHt4hJQ5qbBOtuStZ77IYtNEAXO10NL7zaX7c9926kLcfIkeo', 'AIz-Gdkhl2uXlk7FEXFqlZCFMsyyiN_gpk3q_xbFAeEoq9khc38', '0393371f2d8c344e0b453c17c986f554727e8662049ede25a58cfdaf8334bee4', '示例大学', '物理学院', 6, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (7, 7, 'b49g93s1-Ao_hRl3pWJPeFULw3GsvW6dx-WnAIU256a5ibvAj-xTTTo', 'M7rFmOFHibXzSEKWQBj3hsf1D7wplx98fcUzcqwYIXU24IJ-vkw', '35545416e94703754740afb92a712b7eb7d6d2e2588d4762f5d7d8e8357923f7', '示例大学', '医学院', 7, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (8, 8, 'V4hDKy2bRdLHTSHMZfLEoRJykhtN7_BQNQUuOEnEPCFI_F80UDuzRC4', '71SNDNAiU72nBytv4DFfjKfwFDsFe_6iEs5glSJnWIVdFT4qWSs', '45faae0e1784d032d9644a084281600bdbcc50846026e2bd213a858ee3e423c7', '示例大学', '外国语学院', 8, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (9, 9, 'tkkIaN3dloO4zOOLsZn828WBrGjH3KAUYfk3ijpCsiqC9y9hLr4wpjU', 'xJVRSAD6iGW4ll6Qxze5Mz6xpXSsU5ye4Q5k-lz9hOpPitg4xhM', 'c8d230abb125b6bb690977f7522200610dc0ff5bdef71078dc9245a636a6a3e1', '示例大学', '地理与海洋科学学院', 9, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (10, 10, '-MIiI1oVAst761M6e-Ppm3FOuWXe98sLcOSiMCq7_KkCKNvAy4CCb3dL', 'DKNm4pFuE_T0GJfD6ovOsUgsOFii6fsMFchwKolSGlq8ozSDj-I', '7ddb78d4df17b21836ebd0e7edb07303e74a6f5b53ffefc677d619fb2b9b7f15', '示例大学', '文学院', 10, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (11, 11, 'gC4zgQ_5o7v9I9PU0p6qnzGDmFCJRNyeVaY_qJLnYHpFJpAiPTQkz5p2', 'azfHSQVfPzfTyf0eXa0PkuskbrHeePO8mNV8fVuqP6bYyrruA90', '2d5d9b2981bdb5ae0ca8901e5f9c0f581d4cdf7395c8a40fb259be2d5bd8f2b2', '示例大学', '法学院', 11, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (12, 12, 'iOhiIv4u-FGuHwx8i0wg5XHMaSRVKTz9ymBeVCWw4zLEbR1EUrrVbg-4', 'YOBei1bpMmJqjTxIIvWbXtf-c8Y1skox3Y4oM-A6Jwvm0AMqqEE', 'ffafca18535251ba2ab7038eaa1ee8b93423951b302039f8ddf23b46174847e9', '示例大学', '环境学院', 12, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (13, 13, 'bmjehMAqu3P9GUg6mX1Me4PVXnsHapnDWvCF_vGjzKr80DvpU8HuVicw', 'QNWypN0ln4Z6z8IJ02GDP8NNf8NIRtW6EgO9jemMVdQGmBPokuw', '0d8228504bcd77f2f634fcec320a84de51c07771a6d88069b9240c4718c72e0c', '示例大学', '工程管理学院', 13, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (14, 14, 'WvvigMrSakwfq-2EcbNCwbLOY5soOoMcnHjDVQBWVw7blNAWH46yZI4i', 'E12WPd6bkHsxw7d-dKmOyhVrKUP9kJQFkylMfx9tFivcf842iV8', 'dfa8b3d80cf491bd3cf0a4344413f01fdbb5d7e2519f97881be614fe6f34655e', '示例大学', '历史学院', 14, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (15, 15, 'kp9HfpXAFei-vaF_ajJNMqcEAfUZxw4mo_zZU8EKi1Q94SCrArV-dm21', 'ZMBIl6CoDDMxyCg3S7IHw8Whlsy0G6dRLhd4quGkeczYuWG9_MM', '09cfe2f1fe613e973e52183df24d3a59ccd3ce1e4f7bf7996a4aea68f6dabd49', '示例大学', '数学学院', 15, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (16, 16, '5_VFTf1jAzxXUi6Ic8EJSMssbjFmLiCuM_yaH4O-e-dr0ornVhkfmNhT', '8VeY5iYpaix2z3X1Q8C76O9Q9vvgPL5pomggFOSr-vCdmrQGT8w', '18b3a162775fe247643ab89599333af949698b2c20b8700f5dcbb3d9b506a87b', '示例大学', '化学化工学院', 16, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (17, 17, 'Q7Ggu7hgOyyna8UWSgwTBG_z_-Hsg5H-JsqB14U9xUkzhXr8tDuakYy9', 'P1Q-XaMwrmSGXx7nVV6fvKDMk9sVNYwivFbsicSGKPMDsUhmx0I', '58d5eaf563af76888ab2343941e187bd18b242ef920936467ec5dfda60e3ca16', '示例大学', '人工智能学院', 17, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (18, 18, 'lmPzSSB-ZdyBzis846HZ3vCOkV4fm5p6yAXFT9uTuNERXhxxIyWNWBAn', 'x0ZlAz9HRu6mgF2YzD09Ak-iyL3T_mURpzFfWgXbqrgZZ5e8MqQ', '39093e72c7f3952610959ed97b15d31a4c2c695e1512095fa0631ffeb816b3ed', '示例大学', '社会学院', 18, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (19, 19, '0awtdUDHRRIvXshpDfXpfMoA-vVD4MVlwkj0UPDUjY5x-z3MxHL9hpQA', '-mG74tBTdeGS0bqUhoofk1af37r78Cbl7DRB8vV1fwXd8B_zKWQ', 'e8c169b47d3abfec7a8d1ce48e5f6c8b78b2866c10d3a431ab490da4efb04233', '示例大学', '生命科学学院', 19, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (20, 20, 'r2mIQD74562p9zXpsggPRWqJ3jR2N_T-IwBsFpSqOiW_9uobL87WMwxK', 'Y9BpEglz5otXIrCtVH9Baqq1cYhTFjf1TCbyhw6TaCAIlwXyfKg', 'cf02f84f2029416791dc6db13e43fb55146ba2ef68998ffa690629989bbf0683', '示例大学', '哲学系', 20, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (21, 21, 'A6B-jUYq8oXt_gOz-0RMKn2Rw_UIY7-XzXFWBeXlb9spLbCWvyLq-KKW', 'aFxLpt7RqR13K4UD-u2Hol7eTYO1xohr_sDX23KQVgX1yNUPy2I', '12ad8f2f3cb22ae48ace587927385e475504fbca10c9c191786fa1b48d821523', '示例大学', '建筑与城市规划学院', 21, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (22, 22, 'LF0vGjLp847_vut3nOilkM0B9Bb40uqxTuYTj0kek0gKT96l3--51yot', 'c0As3DTZQ1iUAQgsOiYZrLzw_iYbRj1o2vpeLQreqkRKvR-X3os', 'e3e56039c71ca2c3c6b6ba9a85bc815d640cc4004a5402d1ff762854a582f0dd', '示例大学', '电子科学与工程学院', 22, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (23, 23, 'o7dXfBg1y9XaVsZyHMRJ8WG1QI6TTT06Ez0qognHXXk6fyk6rDHD3LNI', 'xA2xyor8fNbq1IwFTQtN_Eb-0kGXNGxulmmL0dGrKW-DrPblwJs', 'dd3a523abecb31dc522716270fee84ba5c74b67fb125c4bc8f02191a76263f1b', '示例大学', '教育研究院', 23, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (24, 24, 'F7TAY4a4KZWbXgi7vA9Im2KnDU6Aeqv7dWffxSRs8du1IBFDrF2sdcf2', 'o4VHYkFqBYxCRUnTf02hG5z0h4OJYfWTdkvRntWCO6qNQTMZU1A', '577c36fda2142680c3254dcf33de2015b7de520a9f6fa40fc5d99a5ae1742e2d', '示例大学', '国际关系学院', 24, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (25, 25, 'AjTVu_q5a1D9MexOR-yii2iIMkFNae6-ZN7mmGPNsAIw3prkEVbDLBDw', '1wI6wsyqZIF5GE-wQ-kRglt_OBk0tq2bQCJWCkULRg6gkIfraBk', '0cda3d9131fbb745dad5b40c4ff826b2b979303a6aed4c918ab3c40f270c6405', '示例大学', '天文与空间科学学院', 25, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (26, 26, 'h-a6VYVD4U2tB5UExC-KIYmubh3PPXGTNb2toJwUrdSbeyAl6ytTkgB5', 'Hck35UKtNNtTimgkps2Y87pk7k6RYIEoXim6kMjDDxqnZ_XT3lw', '27c8f96ef659811235a8de37e9bc5f603a1f22dcd5c71fc14d40058eeaffb304', '示例大学', '管理学院', 26, 'VERIFIED', 1, @seed_time - INTERVAL 29 DAY),
  (27, 27, 'lNwvFi1Yq2qon5aXiys0HwxenNLWg-1-PvMsIEDfv4cqBgPSbHBaYdB7', 'Wr8jWbcd9IGHRiqEi0CdCKSF8sB5ixhsgzXg8ubPncBvHqj7d1Y', '24c7d84077b6c3568d5ed88ec43acd0ca3c36545b93b277b9f1c8cbefaeec830', '示例大学', '软件学院', 27, 'PENDING', NULL, NULL),
  (28, 28, 'd63759tUnUWW24wqh-QyJUa3TD99RonqrmG40UxuqQK01U1_JO_R7C7Q', 'j16JygD0sBMgyjHu4nxyGybWfV6h8pfBUaGES_VrpdfOZgs_mps', '951a116929586015b406ef61dee4f6787cce6b3c58c849ea72795b35f1eb7d6b', '示例大学', '商学院', 28, 'PENDING', NULL, NULL);

INSERT INTO campus_verifications(id,user_id,real_name_cipher,student_number_cipher,student_number_hash,school,department,evidence_file_id,status,reviewer_id,reviewed_at) VALUES
  (31,31,'Rl6nRLMBHAdu1HyWUaMsN6_uDyGrrB18c_7GO9gvAv9RYSpMhQ','c1yc5cesOhtOi1BqmlUkFZTJUEbI9BOw_j4gZBDpDvrH71r6eetrXw','948cd06282577826216d9596c7253cd2558b5c9d0b72b77f9bb77473cff9710d','示例大学','艺术学院',36,'VERIFIED',1,@seed_time - INTERVAL 696 HOUR),
  (32,32,'2K7EXgaTKSjoFfczAf-NT_rblNKDBq20N1bEvcmhvP2xBg','eYO15X3M1OO3W-Fo453ivQytUg_xjcHyNzOtKov5as5DyiZiQxti4g','edddcef37dc365eea0dbb184d76c969935369e8c6028ae14b07f73877fdd569b','示例大学','智能科学与技术学院',37,'VERIFIED',1,@seed_time - INTERVAL 696 HOUR),
  (33,33,'N3PowSpjirvvRrRdxIrjsVvh0V6IPAzGMdQqUWEJ5U8oeK-cUw','EQJACAj_RFb4KtgY3xwyntXqrdIh9pGQJu2EDOVoWB8EKTUJDLjd6A','db12fd7a6fc62ada662df18bd5394f58f24b97a6f2bac4f8d51be4c0c2034fca','示例大学','传媒学院',38,'VERIFIED',1,@seed_time - INTERVAL 696 HOUR),
  (34,34,'B52m-OAAh-03knA1B2Pb9dHDNtBpKGSw5MSmDYNkCxauJg','3c7a1U4kE-i1-6HrgSURqsDg2wEuVGg-09uJvmgne7-rAEnqAlTd9g','6e01a33ead45d6754284b34cfa4e3e9012f8947f18e62c3e6e07107c9aaa8068','示例大学','集成电路学院',39,'VERIFIED',1,@seed_time - INTERVAL 696 HOUR);

UPDATE campus_verifications SET status='REJECTED',reviewer_id=1,reviewed_at=@seed_time - INTERVAL 6 HOUR,
    reject_reason='证明照片右侧被裁掉了，学号最后两位看不清。请补拍完整卡面。' WHERE id=28;
UPDATE campus_verifications SET created_at=IF(status<>'VERIFIED',@seed_time - INTERVAL user_id HOUR,@seed_time - INTERVAL 30 DAY);
UPDATE user_profiles p JOIN users u ON u.id=p.user_id SET p.created_at=u.created_at,p.updated_at=u.created_at;
UPDATE files f JOIN campus_verifications v ON v.evidence_file_id=f.id SET f.created_at=v.created_at;

INSERT INTO posts(id,author_id,title,content,status,comments_closed,created_at,updated_at) VALUES
  (1,2,'杜厦插座图，蹲一个勘误','靠窗最里面那个我插上不充电，换了一根线也不行。画了下我这几天坐过的位置，没标的就是没试过。','PUBLISHED',1,@seed_time - INTERVAL 7800 MINUTE,@seed_time - INTERVAL 7800 MINUTE),
  (2,10,'出《现汉》上下册 18','黄廖版，书有点开胶，笔记集中在语音那一章。四组团自取。更：两本都出了','PUBLISHED',1,@seed_time - INTERVAL 581 MINUTE,@seed_time - INTERVAL 581 MINUTE),
  (3,23,'想问下评教的文字部分老师看得到吗','老师下学期还教我们班，感觉一说那件事就能猜到是我','PUBLISHED',0,@seed_time - INTERVAL 351 MINUTE,@seed_time - INTERVAL 351 MINUTE),
  (4,12,'冬至包饺子缺个人管签到','我得去后厨了，有没有自己也报了活动的可以提前来十分钟接一下门口','PENDING_REVIEW',0,@seed_time - INTERVAL 225 MINUTE,@seed_time - INTERVAL 225 MINUTE),
  (5,27,'考完408的大家都在干嘛','有没有人跟我一样还没对答案的','PUBLISHED',0,@seed_time - INTERVAL 29 MINUTE,@seed_time - INTERVAL 29 MINUTE),
  (6,16,'科大热学A那份自编卷','https://icourse.club/course/23764/
搜「以下是笔者」，有卷子和参考答案。点下载要登录，有科大账号的可以去看看。','PUBLISHED',0,@seed_time - INTERVAL 19 MINUTE,@seed_time - INTERVAL 19 MINUTE),
  (7,18,'NotebookLM出的选择题','选最长的能对个八九成吧。。。大家也是这样吗','PUBLISHED',0,@seed_time - INTERVAL 33 MINUTE,@seed_time - INTERVAL 33 MINUTE),
  (8,38,'四级抽到月老的进','你们月老怎么翻的 我写的the old man on the moon 能给分吗','PUBLISHED',0,@seed_time - INTERVAL 615 MINUTE,@seed_time - INTERVAL 615 MINUTE),
  (9,32,'学术人格的作品说明有人交了吗','通知就写了一页以内。你们是横着放一页ppt还是竖着的A4啊，竖排我那两张截图里的字完全看不清','PUBLISHED',0,@seed_time - INTERVAL 41 MINUTE,@seed_time - INTERVAL 41 MINUTE),
  (10,39,'150一天通勤单程一个半小时','实习，班车七点就得上，五点半下班。说是有转正机会但是没说比例。只拿到这一个offer，去不去啊','PUBLISHED',0,@seed_time - INTERVAL 148 MINUTE,@seed_time - INTERVAL 148 MINUTE),
  (11,20,'周一第一节随堂考，进门还有人不知道','群里问能不能帮他把书带过去。我说闭卷啊，他说啊？','PUBLISHED',0,@seed_time - INTERVAL 283 MINUTE,@seed_time - INTERVAL 283 MINUTE),
  (12,3,'DeepSeek Flash 1214','这版怎么这么费token。。有人对比过更新前后吗','PUBLISHED',0,@seed_time - INTERVAL 174 MINUTE,@seed_time - INTERVAL 174 MINUTE),
  (13,33,'浦口有卖荠菜馅水饺的吗','rt 想吃荠菜的 有无推荐','PUBLISHED',0,@seed_time - INTERVAL 837 MINUTE,@seed_time - INTERVAL 837 MINUTE),
  (14,26,'仙林出考研家当 书都不要钱','张宇1000题写到一半，肖四肖八画得比较花。坐垫8，折叠书架5，那个特厚的透明笔袋谁来拿都送。太沉了自己来三组团搬哈','PUBLISHED',0,@seed_time - INTERVAL 415 MINUTE,@seed_time - INTERVAL 415 MINUTE),
  (15,34,'大作业真的有必要做rag吗','就七个pdf，加起来也就四万多字。我们组有个人一直说直接塞进去就行，我主要怕验收的时候老师问那你们干了啥','PUBLISHED',0,@seed_time - INTERVAL 291 MINUTE,@seed_time - INTERVAL 291 MINUTE),
  (16,4,'鼓楼跨年蛋糕还差两个人','想订个六寸的，图是给店里看的参考，问了一下做不了一模一样的。31号晚上南园分，四个人一人二十多','PUBLISHED',0,@seed_time - INTERVAL 715 MINUTE,@seed_time - INTERVAL 715 MINUTE),
  (17,35,'仙林有考完研出书架的吗','想要那种能调角度的，放得下摊开的王道，最好有夹子。三组团附近我去拿','PUBLISHED',0,@seed_time - INTERVAL 1800 MINUTE,@seed_time - INTERVAL 1800 MINUTE),
  (18,8,'下学期课表是不是要等考试考完才看得到','想提前跟实习那边说一周能去几天，我最后一门在一月六号','PUBLISHED',0,@seed_time - INTERVAL 311 MINUTE,@seed_time - INTERVAL 311 MINUTE),
  (19,15,'求线代往年卷，最好有回忆版答案','群文件那份到第六题就没了，我一直以为只有六道题，今天才知道背面还有','PUBLISHED',0,@seed_time - INTERVAL 650 MINUTE,@seed_time - INTERVAL 650 MINUTE),
  (21,6,'后车筐 10块 已出','黑色铁丝网那款，带俩卡扣，买菜用过一次。车卖了居然把筐忘了','PUBLISHED',1,@seed_time - INTERVAL 695 MINUTE,@seed_time - INTERVAL 695 MINUTE),
  (22,37,'Steam冬促你们买了啥','想买一个每次能玩十五分钟就停的。别推文明了，上次开一把出来早饭都没了','PUBLISHED',0,@seed_time - INTERVAL 482 MINUTE,@seed_time - INTERVAL 482 MINUTE),
  (23,12,'评教别等到所有课都考完','刚看教务处通知，哪门出成绩哪门就关。我那门上个月就结课了，还好赶上了','PUBLISHED',0,@seed_time - INTERVAL 305 MINUTE,@seed_time - INTERVAL 305 MINUTE),
  (24,28,'大家一个月花多少钱在ai上','学生优惠快到期了，想问下文科生有必要自己续吗，平常也就读下论文偶尔跑跑stata','PUBLISHED',0,@seed_time - INTERVAL 145 MINUTE,@seed_time - INTERVAL 145 MINUTE),
  (25,22,'拔掉串口温度还一直是25度','大作业用 Codex 改了串口，断开以后程序也没退出，界面一直停在最后一次的数。我截了下日志，后面没收到数据怎么还在刷新啊','PUBLISHED',0,@seed_time - INTERVAL 861 MINUTE,@seed_time - INTERVAL 861 MINUTE),
  (26,31,'有人试过拿 Lyria 4 给自己的歌编曲吗','哼了两遍副歌进去，吉他铺得很好，结果第二段给我换了个调。想找个会扒和弦的听一下','PUBLISHED',0,@seed_time - INTERVAL 151 MINUTE,@seed_time - INTERVAL 151 MINUTE),
  (28,14,'复联5 看完能不能忍到下周再换头像','舍友怕剧透把群都屏蔽了，打开外卖软件取餐发现楼下有人在大声讨论结局','PUBLISHED',0,@seed_time - INTERVAL 1438 MINUTE,@seed_time - INTERVAL 1438 MINUTE),
  (29,19,'明天仙林骑车也要绕行','保卫处的图放下面了。考试这两天早上六点半到下午六点，去仙一仙二的先看一下封闭范围。
https://bwc.nju.edu.cn/01/31/c64525a852273/page.htm','PUBLISHED',0,@seed_time - INTERVAL 3360 MINUTE,@seed_time - INTERVAL 3360 MINUTE),
  (30,40,'有没有人跟家里说已经考完了以后反而不敢接视频','我妈只是想问我晚饭吃了啥。我在对话框里打了删删了打，最后发了张砂锅的照片','PUBLISHED',0,@seed_time - INTERVAL 740 MINUTE,@seed_time - INTERVAL 740 MINUTE),
  (31,23,'有人在实习工位上练试讲吗','中午趁会议室没人进去试讲，讲到同学们看黑板这句话的时候，屏幕亮了，对面分公司连进来了','PUBLISHED',0,@seed_time - INTERVAL 2516 MINUTE,@seed_time - INTERVAL 2516 MINUTE),
  (33,11,'考完才发现上个月收藏的秋招链接全灰了','法学生，没过法考，想投南京这边的合规岗。现在是继续翻补录还是等年后春招','PUBLISHED',0,@seed_time - INTERVAL 410 MINUTE,@seed_time - INTERVAL 410 MINUTE),
  (34,21,'建筑馆谁有白卡纸','模型做成图里这种全白的，屋顶差一块，想要1mm厚的，20×30就够。现在能来取','PUBLISHED',0,@seed_time - INTERVAL 1187 MINUTE,@seed_time - INTERVAL 1187 MINUTE),
  (35,10,'想看下文科同学怎么写 AI 使用说明','课程论文允许润色，要附记录。我让它调了下引号和脚注样式，还要把十七页对话全放后面吗','PUBLISHED',0,@seed_time - INTERVAL 3390 MINUTE,@seed_time - INTERVAL 3390 MINUTE),
  (36,36,'有人换复习提纲吗','我有社会心理学，截了一小段看下格式。按上课顺序整理的，还差最后两讲。想换本学期的传播学','PUBLISHED',0,@seed_time - INTERVAL 76 MINUTE,@seed_time - INTERVAL 76 MINUTE),
  (37,41,'六级听力耳机出掉 10r','仙林 电池送你，刚考过一次。可试','PUBLISHED',0,@seed_time - INTERVAL 405 MINUTE,@seed_time - INTERVAL 405 MINUTE),
  (38,6,'仙林收个科学计算器','周三用，图里这种有矩阵功能的最好，借两天也行。我拿杯咖啡换','PUBLISHED',0,@seed_time - INTERVAL 2865 MINUTE,@seed_time - INTERVAL 2865 MINUTE),
  (39,25,'有拍双子座的帮忙看看吗','那晚拍了八百多张，想问下怎么区分是飞机、卫星还是流星？找了两张有亮线的参考图，类似这种','PUBLISHED',0,@seed_time - INTERVAL 782 MINUTE,@seed_time - INTERVAL 782 MINUTE),
  (40,29,'看到别的学校在聊淡化绩点','我大一第一学期还没出分，已经会算一门三学分从85掉到84影响多少了。你们是从什么时候开始不算的','PUBLISHED',0,@seed_time - INTERVAL 252 MINUTE,@seed_time - INTERVAL 252 MINUTE),
  (42,5,'元旦晚会主持人穿黑西装会不会像来答辩的','刚找隔壁借了一身，一共四个人来问我面试顺不顺利','PUBLISHED',0,@seed_time - INTERVAL 325 MINUTE,@seed_time - INTERVAL 325 MINUTE),
  (43,17,'有没有不用在宿舍开一晚上电脑的办法','跑实验要盯一条曲线，第三个epoch开始风扇吵得我室友换了头睡。我是把电脑拿实验室去还是申请卡','PUBLISHED',0,@seed_time - INTERVAL 5280 MINUTE,@seed_time - INTERVAL 5280 MINUTE),
  (44,43,'仙林有人下国际象棋吗','棋我有。想找人当面下十分钟快棋，线上老是下着下着就切出去看消息了','PUBLISHED',0,@seed_time - INTERVAL 398 MINUTE,@seed_time - INTERVAL 398 MINUTE),
  (45,15,'断棍问题到底默认哪一种','跟室友算出来的概率不一样，一对发现第一步就不一样。图里是我们俩各自理解的切法。原题就一句把一根棍子随机分成三段，问能拼成三角形的概率','PUBLISHED',0,@seed_time - INTERVAL 1773 MINUTE,@seed_time - INTERVAL 1773 MINUTE),
  (46,32,'30号西区去无锡硕放凑车','下午四点多的航班，想十二点走。两个人一个大箱子，还能坐一位','PUBLISHED',0,@seed_time - INTERVAL 1272 MINUTE,@seed_time - INTERVAL 1272 MINUTE),
  (48,8,'六级国潮我全程写的 Chinese fashion','刚看完别人回忆的原文发现还有一句没翻，算了算了关了','PUBLISHED',0,@seed_time - INTERVAL 3022 MINUTE,@seed_time - INTERVAL 3022 MINUTE),
  (49,7,'鼓楼附近有没有只招寒假一个月的店','只想攒个下学期的房租。咖啡店问了三家都要干三个月以上','PUBLISHED',0,@seed_time - INTERVAL 2033 MINUTE,@seed_time - INTERVAL 2033 MINUTE),
  (51,2,'想拿这张做个挂件','群里投票投出来的，有想要的嘛？我问下做多少个能便宜点','PUBLISHED',0,@seed_time - INTERVAL 53 MINUTE,@seed_time - INTERVAL 53 MINUTE),
  (52,33,'晚上十一点别点开','本来想录一期宿舍四个人轮流推荐夜宵。第一天点了这个，第二天剩下三个人说还吃这个','PUBLISHED',0,@seed_time - INTERVAL 2222 MINUTE,@seed_time - INTERVAL 2222 MINUTE),
  (53,5,'篮球赛推送封面二选一','推送的横图要裁很窄。大家喜欢第一张已经进了的还是第二张卡在框上的？都是参考图，周五去拍','PUBLISHED',0,@seed_time - INTERVAL 4430 MINUTE,@seed_time - INTERVAL 4430 MINUTE),
  (54,25,'蹲几个能印星空明信片的店','想印这三种颜色，第一次打样出来全黑，师傅说我手机太亮了。仙林有能先印一张看看的吗','PUBLISHED',0,@seed_time - INTERVAL 4779 MINUTE,@seed_time - INTERVAL 4779 MINUTE),
  (55,10,'收中国文学史第三卷 单本','书店找了一圈都要全套，偏偏就缺这本。笔记多最好，我就翻半个月','PUBLISHED',0,@seed_time - INTERVAL 6442 MINUTE,@seed_time - INTERVAL 6442 MINUTE),
  (56,12,'四张里哪张像悬疑小说封面','短篇刚写完三千字，已经开始挑封面了。别管我','PUBLISHED',0,@seed_time - INTERVAL 7341 MINUTE,@seed_time - INTERVAL 7341 MINUTE),
  (57,9,'送山地车挡泥板一对','后面是图里这种短的，装在座管上。有一道裂纹，螺丝还在。要的骑车来东门试下，合适直接装走','PUBLISHED',0,@seed_time - INTERVAL 1325 MINUTE,@seed_time - INTERVAL 1325 MINUTE),
  (59,31,'想搞次整张专辑从头放到尾的听歌会','不切歌不聊歌，听完大家就走。第一场我带唱机，有想来的吗','PUBLISHED',0,@seed_time - INTERVAL 11800 MINUTE,@seed_time - INTERVAL 11800 MINUTE),
  (60,22,'晚会调音台临时换人了','有玩过这种模拟台的吗？现在人声一推上去就啸叫，明晚彩排想找人帮忙听下。图是类似的，具体型号明天去看','PUBLISHED',0,@seed_time - INTERVAL 2821 MINUTE,@seed_time - INTERVAL 2821 MINUTE),
  (61,3,'寒假回家主机怎么带','机箱包装找不着了，宿舍到家要倒两趟车。想拆了只拿几个贵的走','PUBLISHED',0,@seed_time - INTERVAL 5500 MINUTE,@seed_time - INTERVAL 5500 MINUTE),
  (62,8,'跨年想听live，南京有推荐吗','看了一圈只认识一两个乐队。能蹦起来就行，去年站了三个小时散场打不到车有阴影了','PUBLISHED',0,@seed_time - INTERVAL 9130 MINUTE,@seed_time - INTERVAL 9130 MINUTE),
  (63,17,'Claude Code怎么让它少写点注释','CLAUDE.md里面写了别加注释，刚开的时候还行，聊久了又开始每行都写。大家有用的比较好的提示词吗','PUBLISHED',0,@seed_time - INTERVAL 560 MINUTE,@seed_time - INTERVAL 560 MINUTE),
  (64,34,'苏州收两块实木边角料','图里这种小木块就行，想拿来垫显示器，两块一样高就好，长度要有十厘米。做模型剩下的我来取','PUBLISHED',0,@seed_time - INTERVAL 3409 MINUTE,@seed_time - INTERVAL 3409 MINUTE),
  (65,15,'下周日九点约底线多球','我是刚能连续抽五六个的水平，想互相喂一会儿。不比赛，怕捡球捡一上午','PUBLISHED',0,@seed_time - INTERVAL 1537 MINUTE,@seed_time - INTERVAL 1537 MINUTE),
  (66,14,'雅思剑桥真题11到16整套25','11、12有铅笔记号，后面几本跟新的一样。鼓楼，可以单拿','PUBLISHED',0,@seed_time - INTERVAL 4613 MINUTE,@seed_time - INTERVAL 4613 MINUTE),
  (68,24,'花店能只买三枝吗','想给刚答辩完的师姐送个小小的花束。喜欢第二张的颜色，但她马上要搬家了，送一大捧感觉纯添乱','PUBLISHED',0,@seed_time - INTERVAL 9136 MINUTE,@seed_time - INTERVAL 9136 MINUTE),
  (70,26,'一月想去徒步，求劝退','看这些图已经在搜高铁票了。有没有对新手友好一点的路线，最好能当天回南京','PUBLISHED',0,@seed_time - INTERVAL 12884 MINUTE,@seed_time - INTERVAL 12884 MINUTE),
  (71,20,'抄参考文献把同一本书借了两遍','老师问我俩译本有啥区别，我才发现书名一样译者不一样。现在在图书馆对着两本书找我引的那句话','PUBLISHED',0,@seed_time - INTERVAL 5270 MINUTE,@seed_time - INTERVAL 5270 MINUTE),
  (72,13,'换完轴还是连击','拔了键帽才发现里面脏成这样，清完也没好。现在换了根线又正常了，有人遇到过吗','PUBLISHED',0,@seed_time - INTERVAL 4558 MINUTE,@seed_time - INTERVAL 4558 MINUTE),
  (73,18,'导师说原声再听一遍','转写稿写的是“没有压力”，录音停顿了得有七八秒才说的这句。感觉之前做的编码全得改','PUBLISHED',0,@seed_time - INTERVAL 6154 MINUTE,@seed_time - INTERVAL 6154 MINUTE),
  (74,32,'西区音乐跑的贴纸有人换吗','抽到两张一样的。想凑齐我们组几个人的图鉴，下次组会塞导师文件夹里','PUBLISHED',0,@seed_time - INTERVAL 13717 MINUTE,@seed_time - INTERVAL 13717 MINUTE),
  (75,37,'求能跟室友一起玩的双人游戏','最好是那种一个人掉下去不会把另一个人一起带走的。我们俩已经半个小时没说话了','PUBLISHED',0,@seed_time - INTERVAL 124 MINUTE,@seed_time - INTERVAL 124 MINUTE),
  (77,42,'实习面试完HR问什么时候可以答复','我以为是她给我答复，回了个您方便就好。她说她随时都行。我俩到底谁在等谁啊','PUBLISHED',0,@seed_time - INTERVAL 218 MINUTE,@seed_time - INTERVAL 218 MINUTE),
  (78,6,'仙林卧推找个固定搭子','图是动作参考。才开始练，卧推还在推空杆。想找个时间差不多的一起去，互相保护一下。周三周五下午都可以','PUBLISHED',0,@seed_time - INTERVAL 4690 MINUTE,@seed_time - INTERVAL 4690 MINUTE),
  (79,36,'有那种下课就能把作业交了的通识吗','不怕点名不怕早八，期末真的写不动三千字了','PUBLISHED',0,@seed_time - INTERVAL 9315 MINUTE,@seed_time - INTERVAL 9315 MINUTE),
  (80,11,'鼓楼踢小场的还收人不','大一踢过一年边后卫，现在只能跑二十分钟。缺门将也行，我有手套','PUBLISHED',0,@seed_time - INTERVAL 10336 MINUTE,@seed_time - INTERVAL 10336 MINUTE),
  (82,14,'鼓楼哪里能查到民国时期南京的街巷名','想对照一下汉口路附近以前的门牌号。网上找到几张老地图放大都糊了，校图有纸质的可以看吗','PUBLISHED',0,@seed_time - INTERVAL 7111 MINUTE,@seed_time - INTERVAL 7111 MINUTE),
  (83,25,'收个能调暗的露营灯','想要类似这种提手的，能挂帐篷里。拍星空的时候当个前景，最好能调到很暗，太亮的试过一片白','PUBLISHED',0,@seed_time - INTERVAL 15010 MINUTE,@seed_time - INTERVAL 15010 MINUTE),
  (85,28,'你们汇报的流程图都用啥画','现在用 AI 画出来中文字能看，但连线老是乱指。想找个还能自己拖一下改箭头的','PUBLISHED',0,@seed_time - INTERVAL 3930 MINUTE,@seed_time - INTERVAL 3930 MINUTE),
  (86,5,'冬天拍花怎么把背景拍黑','校报约了一张竖图，想要这种只看得清花瓣的。借得到黑布，有必要带盏灯吗','PUBLISHED',0,@seed_time - INTERVAL 12508 MINUTE,@seed_time - INTERVAL 12508 MINUTE),
  (88,2,'手账买周计划还是一天一页','今年这本从四月空到十二月，昨天拿来当数据库草稿纸了。明年想接着记，求推荐薄一点的','PUBLISHED',0,@seed_time - INTERVAL 4930 MINUTE,@seed_time - INTERVAL 4930 MINUTE),
  (89,29,'谁的收音机落在走廊窗台了','考试结束顺着人群走的时候看到的，灰的，背后贴了只卡皮巴拉。已经交给一楼老师','PUBLISHED',0,@seed_time - INTERVAL 12236 MINUTE,@seed_time - INTERVAL 12236 MINUTE),
  (90,38,'琴房哪间琴的踏板没杂音啊','我想录作业，刚才那间右踏板松开就咯吱一声，录出来比最后一个和弦还响。浦口','PUBLISHED',0,@seed_time - INTERVAL 1680 MINUTE,@seed_time - INTERVAL 1680 MINUTE),
  (91,22,'有人寒假想一起做个小键盘吗','想试下图里这种小键盘，自己画板子打样。我手里还有一袋红轴，可以分一半','PUBLISHED',0,@seed_time - INTERVAL 6022 MINUTE,@seed_time - INTERVAL 6022 MINUTE),
  (92,39,'在南京租房两个月押一付三正常吗','转租的说先收三个月再退我一个月。我实习总共才七周，想问问大家短租都去哪看的','PUBLISHED',0,@seed_time - INTERVAL 922 MINUTE,@seed_time - INTERVAL 922 MINUTE),
  (93,10,'清书 6元一本 两本10元','长日将尽、献给阿尔吉侬的花束、夜晚的潜水艇。第一本书脊晒褪色了。要走了不想寄回家','PUBLISHED',0,@seed_time - INTERVAL 1333 MINUTE,@seed_time - INTERVAL 1333 MINUTE),
  (94,41,'奖学金到了。把去年跟我姐借的两千还给她了','她收了。过了五分钟给我发了个购物车截图，里面有我俩暑假试过没舍得买的两双鞋','PUBLISHED',0,@seed_time - INTERVAL 2870 MINUTE,@seed_time - INTERVAL 2870 MINUTE),
  (95,16,'闭卷可以带一张A4，怎么决定写啥','目前字已经小到我得用手机拍照放大才能看了。准备重抄，想听听你们的取舍','PUBLISHED',0,@seed_time - INTERVAL 711 MINUTE,@seed_time - INTERVAL 711 MINUTE),
  (96,40,'19号在仙林借我尺子的女生','最后一场出来没看到你，我先带回来了。十五厘米，背后有两个字母，看到敲我','PUBLISHED',0,@seed_time - INTERVAL 2104 MINUTE,@seed_time - INTERVAL 2104 MINUTE),
  (97,36,'南京到合肥有带猫一起拼车的吗','一月上旬。猫在家比较乖，出门怕生，我自己带航空箱。有人也准备带猫回家吗','PUBLISHED',0,@seed_time - INTERVAL 1480 MINUTE,@seed_time - INTERVAL 1480 MINUTE),
  (98,17,'GPT 给我的 DOI 打开是一篇研究玉米的','我问的是视频表征学习。标题、卷期、作者看着都挺像那么回事，点开看到玉米田那刻真的很清醒','PUBLISHED',0,@seed_time - INTERVAL 209 MINUTE,@seed_time - INTERVAL 209 MINUTE),
  (99,4,'下学期看课表和选课的时间','本科课表1月8号下午五点出，11号上午十点开始选。原通知在这，往下翻到选课那一段。
https://jw.nju.edu.cn/00/2d/c26263a852013/page.htm','PUBLISHED',0,@seed_time - INTERVAL 141 MINUTE,@seed_time - INTERVAL 141 MINUTE),
  (100,21,'评图前夜的打印店到底几点关门','如果凌晨三点发文件，早上八点拿是不是有点太看得起自己的排版速度','PUBLISHED',0,@seed_time - INTERVAL 2367 MINUTE,@seed_time - INTERVAL 2367 MINUTE),
  (102,24,'寒假留校能不能把鱼缸也搬过去','可能要集中住宿，缸里有几条燕鱼和水草。之前留过校的同学是整缸搬还是找人接手了呀','PUBLISHED',0,@seed_time - INTERVAL 187 MINUTE,@seed_time - INTERVAL 187 MINUTE),
  (103,13,'【已拼到】仙林拼3mm透明亚克力','准备切个小车底盘，板子300×150，我用掉左上角这一块。剩下的有人一起吗，今晚发dxf给我','PUBLISHED',1,@seed_time - INTERVAL 4598 MINUTE,@seed_time - INTERVAL 4598 MINUTE),
  (104,23,'访谈转写把我们学校全写成了男大','我用替换全部改完以后又把“那名男大学生”改成了“那名南大学生”。老师刚问我怎么知道人家是哪个学校的','PUBLISHED',0,@seed_time - INTERVAL 807 MINUTE,@seed_time - INTERVAL 807 MINUTE),
  (105,27,'今年考英语一的时候突然很想上高中','那时候一交卷就有人冲过来问我选的啥，那天出了考场我都不知道跟谁说','PUBLISHED',0,@seed_time - INTERVAL 3130 MINUTE,@seed_time - INTERVAL 3130 MINUTE),
  (107,31,'浦口出有线耳机 15','出图里下面那副有线的，上面那对不出。排练室可以试','PUBLISHED',0,@seed_time - INTERVAL 3318 MINUTE,@seed_time - INTERVAL 3318 MINUTE),
  (109,19,'羊山湖这两天还有鸳鸯吗','想带家里小朋友去找这种公的，图是网上找的给他认鸟用的。最近见过的能不能说下在哪边','PUBLISHED',0,@seed_time - INTERVAL 568 MINUTE,@seed_time - INTERVAL 568 MINUTE),
  (110,43,'今年过得最快的一天','下午五点考完出来，发现妈妈从家里带了保温桶。她说上车前又热了一遍。到南京还烫。','PUBLISHED',0,@seed_time - INTERVAL 1740 MINUTE,@seed_time - INTERVAL 1740 MINUTE);

INSERT INTO post_tags(post_id,tag,slot) VALUES
  (1,'仙林',0),
  (1,'自习',1),
  (2,'闲置转让',0),
  (2,'仙林',1),
  (3,'期末周',0),
  (3,'树洞',1),
  (4,'志愿者',0),
  (5,'考研',0),
  (5,'树洞',1),
  (6,'期末周',0),
  (6,'热学',1),
  (7,'期末周',0),
  (7,'AI',1),
  (8,'四六级',0),
  (9,'苏州',0),
  (9,'AI',1),
  (10,'求职',0),
  (10,'实习',1),
  (11,'仙林',0),
  (11,'期末周',1),
  (12,'AI',0),
  (13,'浦口',0),
  (13,'干饭',1),
  (14,'考研',0),
  (14,'闲置转让',1),
  (15,'课设',0),
  (15,'AI',1),
  (16,'跨年',0),
  (16,'鼓楼',1),
  (17,'仙林',0),
  (17,'考研',1),
  (17,'闲置转让',2),
  (18,'期末周',0),
  (18,'选课',1),
  (19,'期末周',0),
  (21,'闲置转让',0),
  (21,'仙林',1),
  (22,'游戏',0),
  (23,'评教',0),
  (23,'期末周',1),
  (24,'AI',0),
  (24,'树洞',1),
  (25,'课设',0),
  (25,'AI',1),
  (26,'浦口',0),
  (26,'音乐',1),
  (28,'电影',0),
  (28,'鼓楼',1),
  (29,'仙林',0),
  (29,'考研',1),
  (31,'求职',0),
  (31,'期末周',1),
  (33,'求职',0),
  (33,'考研',1),
  (34,'期末周',0),
  (34,'鼓楼',1),
  (35,'AI',0),
  (35,'论文',1),
  (36,'期末周',0),
  (37,'闲置转让',0),
  (37,'四六级',1),
  (38,'仙林',0),
  (38,'闲置转让',1),
  (39,'摄影',0),
  (40,'选课',0),
  (40,'树洞',1),
  (42,'跨年',0),
  (43,'AI',0),
  (43,'科研',1),
  (44,'仙林',0),
  (44,'搭子',1),
  (45,'期末周',0),
  (46,'苏州',0),
  (46,'拼车',1),
  (48,'四六级',0),
  (49,'实习',0),
  (51,'仙林',0),
  (51,'猫猫',1),
  (52,'浦口',0),
  (52,'干饭',1),
  (53,'篮球',0),
  (53,'摄影',1),
  (54,'摄影',0),
  (54,'壁纸',1),
  (55,'闲置转让',0),
  (55,'教材',1),
  (56,'读书',0),
  (57,'闲置转让',0),
  (59,'音乐',0),
  (59,'浦口',1),
  (60,'音乐',0),
  (60,'课设',1),
  (61,'宿舍',0),
  (61,'电脑',1),
  (62,'音乐',0),
  (62,'跨年',1),
  (63,'课设',0),
  (63,'AI',1),
  (64,'苏州',0),
  (64,'闲置转让',1),
  (65,'网球',0),
  (65,'仙林',1),
  (66,'考研',0),
  (66,'闲置转让',1),
  (68,'鼓楼',0),
  (68,'鲜花',1),
  (70,'寒假',0),
  (70,'旅行',1),
  (71,'论文',0),
  (72,'键盘',0),
  (73,'毕设',0),
  (73,'访谈',1),
  (74,'苏州',0),
  (74,'音乐跑',1),
  (75,'游戏',0),
  (77,'求职',0),
  (78,'运动',0),
  (79,'选课',0),
  (80,'足球',0),
  (82,'鼓楼',0),
  (83,'摄影',0),
  (83,'闲置转让',1),
  (85,'AI',0),
  (86,'摄影',0),
  (88,'文具',0),
  (89,'四六级',0),
  (90,'音乐',0),
  (90,'树洞',1),
  (91,'电子',0),
  (91,'仙林',1),
  (92,'求职',0),
  (92,'寒假',1),
  (93,'闲置转让',0),
  (93,'仙林',1),
  (94,'树洞',0),
  (95,'期末周',0),
  (96,'失物招领',0),
  (96,'考研',1),
  (97,'寒假',0),
  (97,'拼车',1),
  (98,'AI',0),
  (98,'科研',1),
  (99,'选课',0),
  (100,'鼓楼',0),
  (100,'课设',1),
  (102,'寒假',0),
  (102,'实习',1),
  (103,'课设',0),
  (104,'毕设',0),
  (104,'AI',1),
  (107,'浦口',0),
  (107,'闲置转让',1),
  (109,'仙林',0),
  (109,'观鸟',1),
  (110,'树洞',0);

INSERT INTO post_files(post_id,file_id,sort_order) VALUES
  (1,34,0),
  (51,66,0),
  (52,67,0),
  (53,68,0),
  (53,69,1),
  (54,70,0),
  (54,71,1),
  (54,72,2),
  (56,74,0),
  (56,75,1),
  (56,76,2),
  (56,77,3),
  (59,81,0),
  (61,83,0),
  (62,84,0),
  (65,87,0),
  (68,90,0),
  (68,91,1),
  (70,93,0),
  (70,94,1),
  (70,95,2),
  (80,104,0),
  (86,108,0),
  (88,110,0);
UPDATE files f JOIN post_files pf ON pf.file_id=f.id JOIN posts p ON p.id=pf.post_id SET f.created_at=p.created_at;

INSERT INTO posts(id,author_id,title,content,status,comments_closed,created_at,updated_at) VALUES
  (111,29,'仙林收羽毛球拍 50以内','上课用，线没断就行，不收一对的。顺便问下第一节课要自带拍子吗','PUBLISHED',0,@seed_time - INTERVAL 530 MINUTE,@seed_time - INTERVAL 530 MINUTE),
  (112,17,'表征王的代码开了','https://github.com/zju3dv/SADL
下周组会轮到我。刚往前补到 I-JEPA，有没有也从头看的，想对下笔记。
配图是 I-JEPA 原论文第 3 页图 3 https://arxiv.org/pdf/2301.08243#page=3','PUBLISHED',0,@seed_time - INTERVAL 183 MINUTE,@seed_time - INTERVAL 183 MINUTE),
  (113,35,'杜厦一楼捡到一只左耳机','杜厦一楼靠门，把自己那只放回盒子才发现桌上还有一只白的。已交服务台，别来座位找我啦','PUBLISHED',0,@seed_time - INTERVAL 406 MINUTE,@seed_time - INTERVAL 406 MINUTE),
  (114,4,'南园出24寸显示器 180可刀','1080p 75Hz，HDMI线和电源都在。右下有个亮点，白底看不出，黑底明显。盒子没了，南园自提。找了张差不多的桌搭给大家看下大小，亮点拍不出来，带电脑来试吧','PUBLISHED',0,@seed_time - INTERVAL 63 MINUTE,@seed_time - INTERVAL 63 MINUTE),
  (115,22,'本质哥那个群到底多少人啊','我已经在三个完全不相关的群看到有人说他也在群里了','PUBLISHED',0,@seed_time - INTERVAL 340 MINUTE,@seed_time - INTERVAL 340 MINUTE),
  (116,23,'期末复习记录 防止我又睡过去','今天打算重做前五章作业，先把进度发一下

更：还在第二章，之前跟着答案写没觉得题有这么多。。。','PUBLISHED',0,@seed_time - INTERVAL 841 MINUTE,@seed_time - INTERVAL 180 MINUTE),
  (117,32,'苏州去北站，早上六点缺一','周六，校门口上车。现在三个人两个箱子，再来个只带包的吧','PUBLISHED',0,@seed_time - INTERVAL 141 MINUTE,@seed_time - INTERVAL 141 MINUTE),
  (118,7,'求汉口路一个人吃的馆子','夜班出来不想吃面了，二十左右，最好能点半份菜','PUBLISHED',0,@seed_time - INTERVAL 159 MINUTE,@seed_time - INTERVAL 159 MINUTE),
  (119,9,'仙林收辆通勤车 150以内','想找图里这种低跨的，有车筐最好。座管能调，刹车得灵。新旧无所谓，能先试骑一圈吗','PUBLISHED',0,@seed_time - INTERVAL 201 MINUTE,@seed_time - INTERVAL 201 MINUTE),
  (120,27,'体育课的定向越野到底在干啥','路痴，第一次来仙林找宿舍绕了四十分钟。这个是不是不太适合我','PUBLISHED',0,@seed_time - INTERVAL 214 MINUTE,@seed_time - INTERVAL 214 MINUTE),
  (122,2,'收个20寸登机箱，轮子好推就行','20寸，预算80。我的箱子刚在二源广场掉了一个轮，剩下三个也快不行了。最好能让我装两本书拖一圈试试','PUBLISHED',0,@seed_time - INTERVAL 324 MINUTE,@seed_time - INTERVAL 324 MINUTE),
  (123,8,'捞昨晚敬文门口弹琴的女生','你走了之后有个小朋友拿树枝当话筒，把你没唱完的最后一句唱完了。特别可爱，想让你知道一下','PUBLISHED',0,@seed_time - INTERVAL 356 MINUTE,@seed_time - INTERVAL 356 MINUTE),
  (124,34,'苏州借一下2.5的内六角','图里这种L形的。宿舍那把3的塞不进去，2的直打滑。借五分钟自己来拿','PUBLISHED',0,@seed_time - INTERVAL 93 MINUTE,@seed_time - INTERVAL 93 MINUTE),
  (125,30,'收到第一封拒信了','居然还有点高兴，投出去二十几份终于有人理我了','PUBLISHED',0,@seed_time - INTERVAL 430 MINUTE,@seed_time - INTERVAL 430 MINUTE),
  (126,31,'跨年缺一个键盘手','浦口，排《普通朋友》，降全音。鼓贝斯吉他主唱都齐了。周三晚上和周六下午各排一次，现场有琴。能来的私我','PUBLISHED',0,@seed_time - INTERVAL 472 MINUTE,@seed_time - INTERVAL 472 MINUTE),
  (127,16,'已找回！化学楼到四组团丢了一只手套','灰色右手，拇指补过，姥姥织的。
更：挂在车把手上了，谢谢路过的好心人！！','PUBLISHED',1,@seed_time - INTERVAL 513 MINUTE,@seed_time - INTERVAL 513 MINUTE),
  (128,20,'很久没觉得食堂这么好吃了','下午答完辩，打开手机全是问结果的。排到我了阿姨也问我，问我要不要浇点汤','PUBLISHED',0,@seed_time - INTERVAL 578 MINUTE,@seed_time - INTERVAL 578 MINUTE),
  (129,3,'送一根C转DP，另出笔记本支架','线1米5，我这边能上2k144。支架是图里这种铝合金的，边上掉了个胶垫，15块','PUBLISHED',0,@seed_time - INTERVAL 620 MINUTE,@seed_time - INTERVAL 620 MINUTE),
  (132,21,'收手推车/借也行','准备收个24寸显示器，量了下比我想象的大好多，谁能借个车从南园拖到建筑馆？会还的！','PUBLISHED',0,@seed_time - INTERVAL 817 MINUTE,@seed_time - INTERVAL 817 MINUTE),
  (133,12,'周末修车摊招个人帮忙签到','到场的师傅和志愿者自己签，帮忙看一下领工具有没有漏填。中午包饭','PENDING_REVIEW',0,@seed_time - INTERVAL 905 MINUTE,@seed_time - INTERVAL 905 MINUTE),
  (134,39,'这俩橘白是一只吗','杜厦周围还有几只啊，翻相册越看越不像同一只','PUBLISHED',0,@seed_time - INTERVAL 9 MINUTE,@seed_time - INTERVAL 9 MINUTE),
  (135,11,'周五南站拼车 还差一个','早上六点二十南园门口，赶八点前的车。司机说大箱子最多放两个，目前还有一个位置','PUBLISHED',0,@seed_time - INTERVAL 268 MINUTE,@seed_time - INTERVAL 268 MINUTE),
  (136,17,'为什么训练集准确率比验证集还低','第一轮差了十五个点，跑到第十一轮还差五个。切分是按文件名分的，刚查过没重复，下面是两条曲线','PUBLISHED',0,@seed_time - INTERVAL 1247 MINUTE,@seed_time - INTERVAL 1247 MINUTE),
  (137,41,'在地铁里听见我妈的声音','差点条件反射喊了一声妈。是后排阿姨跟我一个县的，连说“马上就到家”的调子都一样。想买票了','PUBLISHED',0,@seed_time - INTERVAL 1385 MINUTE,@seed_time - INTERVAL 1385 MINUTE),
  (138,6,'【已出】仙林转椅80','黑色带轮子的那把，坐垫边缘有点磨。没电梯，最好找个人一起抬。
更：搬走了','PUBLISHED',1,@seed_time - INTERVAL 1496 MINUTE,@seed_time - INTERVAL 1496 MINUTE),
  (139,24,'山姆麻薯有人分吗','想吃两个，但上次一个人吃完一盒之后有半年没碰过了','PUBLISHED',0,@seed_time - INTERVAL 1590 MINUTE,@seed_time - INTERVAL 1590 MINUTE),
  (140,28,'有没有人跟我一样退了课还在上','前几周没舍得退，上周终于退了。今天早八走到教室门口才想起来','PUBLISHED',0,@seed_time - INTERVAL 1680 MINUTE,@seed_time - INTERVAL 1680 MINUTE),
  (141,14,'南园丢了台黑色相机','最后一次用是在水房附近。黑机身配红黑肩带，和图里差不多。肩带断过缝了一截，机身编号可以核对。捡到麻烦私信我一下','PUBLISHED',0,@seed_time - INTERVAL 1770 MINUTE,@seed_time - INTERVAL 1770 MINUTE),
  (142,43,'方肇周 羽毛球双打 3等1','周日下午两点到四点，场地已订，球费平摊。新手局，能发过网就来','PUBLISHED',0,@seed_time - INTERVAL 2030 MINUTE,@seed_time - INTERVAL 2030 MINUTE),
  (144,15,'概率论能带函数计算器吗','手头有台 fx-991CN X，老师只说不能编程。上过的同学考试让用这款吗','PUBLISHED',0,@seed_time - INTERVAL 2319 MINUTE,@seed_time - INTERVAL 2319 MINUTE),
  (145,32,'收个二手小米手环','跑步用 8或者9都行，屏幕花无所谓，能撑三天就好。最好有充电线','PUBLISHED',0,@seed_time - INTERVAL 2488 MINUTE,@seed_time - INTERVAL 2488 MINUTE),
  (147,10,'收二手《数据库系统概念》第七版','中译本，紫色封面那本，别的版不用了。可以拿离散数学跟你换','PUBLISHED',0,@seed_time - INTERVAL 2858 MINUTE,@seed_time - INTERVAL 2858 MINUTE),
  (149,2,'数据库最后一节课说这两题考不考啊','发的习题里最后这两道，我记得老师说不展开了，室友说是让我们自己看。到底哪种啊','PUBLISHED',0,@seed_time - INTERVAL 3245 MINUTE,@seed_time - INTERVAL 3245 MINUTE),
  (151,26,'面试让我介绍最熟悉的项目','脑子一片空白，差点开始讲自己怎么把5公里跑进25分','PUBLISHED',0,@seed_time - INTERVAL 3876 MINUTE,@seed_time - INTERVAL 3876 MINUTE),
  (152,44,'便宜印社刊，有社团要拼单吗','印厂说满两百本再便宜一块，差七十本。封面可以不一样，内页得一样厚','PUBLISHED',0,@seed_time - INTERVAL 4208 MINUTE,@seed_time - INTERVAL 4208 MINUTE),
  (153,12,'周末摆摊志愿者签到改到东边了','西连廊在搬东西，到了找穿绿马甲的同学登记，人齐就开摊','PUBLISHED',0,@seed_time - INTERVAL 4477 MINUTE,@seed_time - INTERVAL 4477 MINUTE),
  (154,28,'求帮忙讲座签到','有课去不了，帮我把名字签上就行','REJECTED',0,@seed_time - INTERVAL 4830 MINUTE,@seed_time - INTERVAL 4830 MINUTE),
  (155,44,'社团物料团购每天开团','加急贴纸、挂绳、横幅都有，私聊发你报价表，每天都能拼','HIDDEN',0,@seed_time - INTERVAL 5231 MINUTE,@seed_time - INTERVAL 5231 MINUTE),
  (156,33,'摄影课找人互拍 已约到','下午有空的来，想试试逆光。已约到同学，删啦','DELETED',0,@seed_time - INTERVAL 5740 MINUTE,@seed_time - INTERVAL 5740 MINUTE),
  (157,5,'找两位同学试镜头，不收费','想拍一组赶早八的照片，背书包跑就行，不用真迟到。周三早上在二源广场，拍完原图给你','PUBLISHED',0,@seed_time - INTERVAL 6387 MINUTE,@seed_time - INTERVAL 6387 MINUTE),
  (158,3,'【已出】闲置固态一块','换下来的三星盘，95，当面测完再拿走，仙林自取','PUBLISHED',1,@seed_time - INTERVAL 7035 MINUTE,@seed_time - INTERVAL 7035 MINUTE),
  (159,9,'有人出二手搬家小拖车吗','上次搬椅子欠室友两顿饭，寒假再搬他应该不会理我了','PUBLISHED',0,@seed_time - INTERVAL 8562 MINUTE,@seed_time - INTERVAL 8562 MINUTE),
  (160,31,'浦口有没有人拿错变调夹','我的是红色的，跟图里这款一样。现在琴包里多了个银的，周末来排练的同学麻烦看下','PUBLISHED',0,@seed_time - INTERVAL 10295 MINUTE,@seed_time - INTERVAL 10295 MINUTE);

INSERT INTO post_tags(post_id,tag,slot) VALUES
  (111,'仙林',0),
  (111,'闲置转让',1),
  (111,'羽毛球',2),
  (112,'JEPA',0),
  (112,'科研',1),
  (112,'表征王',2),
  (113,'失物招领',0),
  (113,'仙林',1),
  (114,'鼓楼',0),
  (114,'闲置转让',1),
  (115,'具身智能',0),
  (115,'本质哥',1),
  (116,'树洞',0),
  (116,'期末周',1),
  (117,'苏州',0),
  (117,'拼车',1),
  (118,'鼓楼',0),
  (118,'今天吃什么',1),
  (119,'仙林',0),
  (119,'闲置转让',1),
  (119,'骑行',2),
  (120,'选课',0),
  (122,'仙林',0),
  (122,'闲置转让',1),
  (123,'树洞',0),
  (124,'苏州',0),
  (124,'设备互助',1),
  (125,'树洞',0),
  (125,'实习',1),
  (126,'浦口',0),
  (126,'组队',1),
  (126,'音乐',2),
  (127,'失物招领',0),
  (127,'仙林',1),
  (128,'树洞',0),
  (129,'仙林',0),
  (129,'闲置转让',1),
  (129,'设备互助',2),
  (132,'鼓楼',0),
  (132,'闲置转让',1),
  (133,'志愿服务',0),
  (133,'仙林',1),
  (134,'猫',0),
  (134,'仙林',1),
  (135,'鼓楼',0),
  (135,'拼车',1),
  (136,'学习交流',0),
  (137,'树洞',0),
  (138,'闲置转让',0),
  (138,'仙林',1),
  (139,'鼓楼',0),
  (139,'拼单',1),
  (140,'树洞',0),
  (140,'选课',1),
  (141,'鼓楼',0),
  (141,'失物招领',1),
  (142,'组队',0),
  (142,'仙林',1),
  (144,'期末周',0),
  (144,'学习交流',1),
  (145,'苏州',0),
  (145,'闲置转让',1),
  (147,'闲置转让',0),
  (147,'教材',1),
  (149,'树洞',0),
  (149,'期末周',1),
  (151,'树洞',0),
  (151,'实习',1),
  (152,'浦口',0),
  (152,'闲置转让',1),
  (153,'志愿服务',0),
  (154,'求助',0),
  (155,'闲置转让',0),
  (156,'浦口',0),
  (156,'组队',1),
  (157,'摄影',0),
  (157,'仙林',1),
  (158,'设备互助',0),
  (158,'仙林',1),
  (159,'闲置转让',0),
  (159,'仙林',1),
  (160,'浦口',0),
  (160,'音乐',1);

INSERT INTO posts(id,author_id,title,content,status,comments_closed,created_at,updated_at) VALUES
  (161,32,'Skydive 对做具身的影响大吗','https://www.bilibili.com/video/BV1iJUTzWEhP/
看后面那段，延迟这么低的吗？我自己连学校内网远程操控都没这么顺','PUBLISHED',0,@seed_time - INTERVAL 7285 MINUTE,@seed_time - INTERVAL 7285 MINUTE),
  (162,19,'Claude那270个生物学猜想有做这个方向的同学看过吗','翻到一条说蜂鸟可能没有杀伤性T细胞。我搜了一下中文出来的几乎全是这几天的ai新闻，之前有人提过吗？

目录在这 https://www.anthropic.com/conjectures','PUBLISHED',0,@seed_time - INTERVAL 874 MINUTE,@seed_time - INTERVAL 874 MINUTE),
  (163,15,'Claude 那批 Lean 证明求个题目列表','群里有发41的，有人说是59，还有人说56。想找个能看到具体命题的地方，有链接吗','PUBLISHED',0,@seed_time - INTERVAL 512 MINUTE,@seed_time - INTERVAL 512 MINUTE),
  (164,34,'有人跑过 open_solved_jepa 吗','https://github.com/vanwayplus/open_solved_jepa
之前跟着这个第三方复现跑的，现在想换官方的。有没有两个都试过的，单卡大概要留多久？','PUBLISHED',0,@seed_time - INTERVAL 462 MINUTE,@seed_time - INTERVAL 462 MINUTE),
  (165,7,'有上周五那节选修的同学吗','你们那节课英文展示，提问的时候也要说英文吗？我们周三讲 Claude 那个鲨鱼嗅觉的猜想，怕到时候听不懂','PUBLISHED',0,@seed_time - INTERVAL 1540 MINUTE,@seed_time - INTERVAL 1540 MINUTE),
  (166,37,'OpenAI数学题更新记录','https://github.com/openai/math/blob/main/history.md
存一下，之前一直以为这仓库就最开始那几篇','PUBLISHED',0,@seed_time - INTERVAL 156 MINUTE,@seed_time - INTERVAL 156 MINUTE),
  (167,33,'求助 pr字幕能不能全部替换','已经切好轴了，导出来发现夹爪全部识别成假爪。。。几十处手动改好麻烦','PUBLISHED',0,@seed_time - INTERVAL 703 MINUTE,@seed_time - INTERVAL 703 MINUTE),
  (168,11,'Zotero怎么引用github上的东西','法学的，之前没引过代码。想引用OpenAI这次放出来的数学文章，没有期刊页码，是当网页引吗','PUBLISHED',0,@seed_time - INTERVAL 367 MINUTE,@seed_time - INTERVAL 367 MINUTE),
  (169,22,'电子楼附近哪里能借电烙铁','小车摔下去一根线掉了。平时去的那间实验室这周锁了，有没有别的地方能补焊？','PUBLISHED',0,@seed_time - INTERVAL 54 MINUTE,@seed_time - INTERVAL 54 MINUTE),
  (170,39,'Claude生物学猜想那个钱本科生能申吗','有没有人看过申请要求，师兄刚把链接发群里了','PUBLISHED',0,@seed_time - INTERVAL 2013 MINUTE,@seed_time - INTERVAL 2013 MINUTE),
  (171,15,'陶哲轩博客上那篇海滩有人看了吗','https://terrytao.wordpress.com/2026/12/20/ai-and-the-infinite-beach-of-mathematics/
Adam Larios 写的客座文章。最近在纠结要不要继续读数学，想听听在读的学长学姐怎么看','PUBLISHED',0,@seed_time - INTERVAL 1720 MINUTE,@seed_time - INTERVAL 1720 MINUTE),
  (172,25,'求数分上往年期末','最好是近两三年的 回忆版也行 感谢','PUBLISHED',0,@seed_time - INTERVAL 409 MINUTE,@seed_time - INTERVAL 409 MINUTE),
  (174,3,'Lean装完了打开一直转圈','右下角一直显示building，半个多小时了正常吗','PUBLISHED',0,@seed_time - INTERVAL 1824 MINUTE,@seed_time - INTERVAL 1824 MINUTE),
  (175,42,'苏州有做具身的组收本科生吗','大二，没发过论文，跟着做过一点仿真。寒假可以留校，想找个能长期待的组，求推荐','PUBLISHED',0,@seed_time - INTERVAL 272 MINUTE,@seed_time - INTERVAL 272 MINUTE),
  (176,5,'校报收稿','这期想做保研之后换方向的，有没有从工科转文科或者反过来的同学愿意聊聊？可以匿名，站内私信我就好','PUBLISHED',0,@seed_time - INTERVAL 952 MINUTE,@seed_time - INTERVAL 952 MINUTE),
  (177,17,'表征王那个视频有完整版吗','想看他讲JEPA的部分，搜到的全是前面那一句','PUBLISHED',0,@seed_time - INTERVAL 3248 MINUTE,@seed_time - INTERVAL 3248 MINUTE),
  (178,6,'大物斜面小车相对误差都多少啊','四组算下来都差不多低了两成。每次都是从静止放手开始计时的，数据放下面了。你们有这么大吗','PUBLISHED',0,@seed_time - INTERVAL 70 MINUTE,@seed_time - INTERVAL 70 MINUTE),
  (179,14,'求问方志库在校外怎么进','图书馆点进去显示没有权限，在学校的时候能看的，有人遇到过吗','PUBLISHED',0,@seed_time - INTERVAL 692 MINUTE,@seed_time - INTERVAL 692 MINUTE),
  (180,18,'访谈转写大家会把语气词都打出来吗','导师让我把逐字稿附在毕设后面，受访者基本每句话中间都有好几个嗯、就是、然后。有点纠结删多少合适','PUBLISHED',0,@seed_time - INTERVAL 908 MINUTE,@seed_time - INTERVAL 908 MINUTE),
  (181,2,'软工答辩真的是随机抽吗','问问上过的学长学姐，抽一个人上去讲ppt还是老师随便点人问问题啊。前端我是一点没碰过','PUBLISHED',0,@seed_time - INTERVAL 56 MINUTE,@seed_time - INTERVAL 56 MINUTE),
  (182,23,'求一个好用的把课件合并到一起的方法','老师发了二十几个ppt，有横的有竖的。开卷，想缩印到一页四张然后统一编页码，大家咋弄的','PUBLISHED',0,@seed_time - INTERVAL 1109 MINUTE,@seed_time - INTERVAL 1109 MINUTE),
  (183,26,'28考研的看了今年的408还打算考吗','大三，没实习，只有一个比赛。之前是想寒假开始准备考研的，看完今年的题有点动摇了。主要怕万一没考上，大四再去找工作是不是就晚了
有没有边实习边考的学长学姐，想听听大家怎么安排时间的','PUBLISHED',0,@seed_time - INTERVAL 80 MINUTE,@seed_time - INTERVAL 80 MINUTE),
  (184,31,'求扒带软件推荐','想把Lyria生成的一小段里的鼓单独提出来，试了两个网站都能听见贝斯声','PUBLISHED',0,@seed_time - INTERVAL 820 MINUTE,@seed_time - INTERVAL 820 MINUTE),
  (185,12,'【分完了】四组团还有人没吃晚饭吗','冬至包多了，煮好的白菜猪肉和玉米猪肉，自己带碗来拿。现在还有两盘','PUBLISHED',0,@seed_time - INTERVAL 437 MINUTE,@seed_time - INTERVAL 437 MINUTE),
  (186,43,'大家都怎么和家里说的','考完我妈一直问能不能上，我真的不知道啊','PUBLISHED',0,@seed_time - INTERVAL 1507 MINUTE,@seed_time - INTERVAL 1507 MINUTE),
  (187,4,'国际金融最后要交纸质版吗','有人最后一节课听到了吗，我考完当天就走了，想问问能不能让同学带交','PUBLISHED',0,@seed_time - INTERVAL 179 MINUTE,@seed_time - INTERVAL 179 MINUTE),
  (188,21,'建筑学的同学有出切割垫的吗','鼓楼收一块a2，脏点无所谓，别卷边就行','PUBLISHED',0,@seed_time - INTERVAL 623 MINUTE,@seed_time - INTERVAL 623 MINUTE),
  (189,16,'勘误发在哪里了','有机化学周一上午的班，群里往上翻了半天没找到','PUBLISHED',0,@seed_time - INTERVAL 1130 MINUTE,@seed_time - INTERVAL 1130 MINUTE),
  (190,8,'翻译作业那个ai使用说明','改一个词也要把整个对话截图放进去吗，我的附录已经比正文长了','PUBLISHED',0,@seed_time - INTERVAL 712 MINUTE,@seed_time - INTERVAL 712 MINUTE),
  (191,13,'【已收】仙林收个黑色大鼠标垫','60×40以上，纯黑的就行，10块左右我去拿','PUBLISHED',0,@seed_time - INTERVAL 235 MINUTE,@seed_time - INTERVAL 131 MINUTE),
  (192,37,'OpenAI那个BSD的消息有中文解读吗','求个数院低年级能看懂的，英文原文实在啃不动','PUBLISHED',0,@seed_time - INTERVAL 2305 MINUTE,@seed_time - INTERVAL 2305 MINUTE),
  (193,10,'课程论文和上一届选题重了','刚知道去年有个学姐写过同一本书，切入点也差不多。已经写了四千多字了，还有三天交，要和老师说一声吗','PUBLISHED',0,@seed_time - INTERVAL 443 MINUTE,@seed_time - INTERVAL 443 MINUTE),
  (194,28,'简历上还写熟练使用ChatGPT吗','投产品实习，jd里面有一条是会用ai工具。想问下大家这一条一般怎么写','PUBLISHED',0,@seed_time - INTERVAL 1066 MINUTE,@seed_time - INTERVAL 1066 MINUTE),
  (195,32,'学术人格的群码过期了','报名那天填了表没进群，现在再扫就过期了。有人能拉我一下吗？','PUBLISHED',0,@seed_time - INTERVAL 768 MINUTE,@seed_time - INTERVAL 768 MINUTE),
  (196,25,'辅修想问下计组和操作系统先上哪个','只学过程设和数据结构，下学期专业课挺多的，两门肯定没法一起选。有一门还可能和必修撞一个小时。想问下哪门比较适合自己看书补啊','PUBLISHED',0,@seed_time - INTERVAL 238 MINUTE,@seed_time - INTERVAL 238 MINUTE),
  (197,35,'仙林捡到一个考研文具袋','透明的，里面有准考证，已交给门卫了，在东门','PUBLISHED',0,@seed_time - INTERVAL 1682 MINUTE,@seed_time - INTERVAL 1682 MINUTE),
  (198,20,'大家觉得看不懂的证明算证明吗','前几天跟同学讨论Claude写的数学证明。假如Lean能过，也有人确认命题没写错，但是一直没人能把它讲明白，那算解决这个问题了吗？
我觉得算，同学觉得不算，想看看大家怎么想','PUBLISHED',0,@seed_time - INTERVAL 428 MINUTE,@seed_time - INTERVAL 428 MINUTE);

INSERT INTO post_tags(post_id,tag,slot) VALUES
  (161,'具身智能',0),
  (161,'Skydive',1),
  (161,'苏州',2),
  (162,'Claude',0),
  (162,'生物学',1),
  (162,'科研',2),
  (163,'数学',0),
  (163,'Lean',1),
  (163,'Claude',2),
  (164,'表征王',0),
  (164,'JEPA',1),
  (164,'组会',2),
  (165,'生物学',0),
  (165,'Claude',1),
  (166,'数学',0),
  (166,'OpenAI',1),
  (167,'浦口',0),
  (167,'剪辑',1),
  (168,'AI',0),
  (168,'论文',1),
  (168,'署名',2),
  (169,'仙林',0),
  (169,'课设',1),
  (170,'生物学',0),
  (170,'AI',1),
  (171,'数学',0),
  (171,'AI',1),
  (172,'期末周',0),
  (172,'数学',1),
  (174,'开源',0),
  (174,'Lean',1),
  (175,'苏州',0),
  (175,'具身智能',1),
  (176,'校报',0),
  (176,'保研',1),
  (177,'JEPA',0),
  (177,'表征王',1),
  (178,'物理',0),
  (178,'期末周',1),
  (179,'历史',0),
  (179,'论文',1),
  (180,'毕设',0),
  (180,'访谈',1),
  (181,'期末周',0),
  (181,'答辩',1),
  (182,'期末周',0),
  (182,'打印',1),
  (183,'考研',0),
  (183,'秋招',1),
  (184,'音乐',0),
  (184,'AI',1),
  (185,'冬至',0),
  (185,'仙林',1),
  (186,'考研',0),
  (186,'树洞',1),
  (187,'期末周',0),
  (187,'鼓楼',1),
  (188,'鼓楼',0),
  (188,'闲置转让',1),
  (189,'期末周',0),
  (189,'化学',1),
  (190,'翻译',0),
  (190,'AI',1),
  (191,'仙林',0),
  (191,'闲置转让',1),
  (192,'数学',0),
  (192,'OpenAI',1),
  (193,'论文',0),
  (193,'期末周',1),
  (194,'AI',0),
  (194,'求职',1),
  (195,'苏州',0),
  (195,'学术人格',1),
  (196,'选课',0),
  (196,'辅修',1),
  (197,'仙林',0),
  (197,'失物招领',1),
  (198,'哲学',0),
  (198,'数学',1);

INSERT INTO posts(id,author_id,title,content,status,comments_closed,created_at,updated_at) VALUES
  (199,32,'本科生课程','具身智能前沿技术正式更名具身智能科技发展史','PUBLISHED',0,@seed_time - INTERVAL 12 MINUTE,@seed_time - INTERVAL 12 MINUTE),
  (200,40,'看了gpt-ada，感觉学医是对的','看了gpt-ada，眩晕瘫坐了

感觉医生应该是最晚被ai替代的职业之一了

感觉决策还是得人来做（无论是从患者的信心还是背锅的角度看）

感觉人能背锅是不能被ai替代首要价值啊','PUBLISHED',0,@seed_time - INTERVAL 16 MINUTE,@seed_time - INTERVAL 2 MINUTE),
  (201,13,'ada拿花瓶那段有完整版吗','https://openai.com/zh-Hans-CN/index/voyager/
机器人那段，手腕凑过去看花瓶歪没歪那里，想看下原速要停多久。看剪辑感觉它反应比我还快','PUBLISHED',0,@seed_time - INTERVAL 38 MINUTE,@seed_time - INTERVAL 38 MINUTE),
  (202,34,'GPT-Ada 那个 RISC-V 核有代码吗','官网这个视频只看到仿真启动 Linux 的过程。想看看生成的 RTL，有人找到仓库或者附件吗？
https://openai.com/zh-Hans-CN/index/voyager/','PUBLISHED',0,@seed_time - INTERVAL 94 MINUTE,@seed_time - INTERVAL 94 MINUTE),
  (204,3,'有拿到Voyager资格的学校吗','看了下 GPT-Ada 的介绍，写的是合作机构。我们学校这边有课题组在申请吗','PUBLISHED',0,@seed_time - INTERVAL 137 MINUTE,@seed_time - INTERVAL 137 MINUTE),
  (205,25,'南京周边哪里适合晚上拍湖面','想拍参考图里这种有栈桥的夜景，之前去的地方一到晚上对岸的灯全亮了。能开车去，最好当天能回来','PUBLISHED',0,@seed_time - INTERVAL 27 MINUTE,@seed_time - INTERVAL 27 MINUTE),
  (206,5,'采访录音转文字大家用什么','普通话夹一点南京话 一共三个小时左右
飞书的免费时长用完了，求个便宜的','PUBLISHED',0,@seed_time - INTERVAL 268 MINUTE,@seed_time - INTERVAL 268 MINUTE),
  (207,42,'寒假实习只干一个月真有人要吗','看了一圈怎么全是三个月起步的，大三下有课也不能不回学校啊','PUBLISHED',0,@seed_time - INTERVAL 48 MINUTE,@seed_time - INTERVAL 48 MINUTE),
  (208,22,'求模电课后题答案','童诗白第五版，网上找到的第五章后面题号就对不上了','PUBLISHED',0,@seed_time - INTERVAL 5 MINUTE,@seed_time - INTERVAL 5 MINUTE),
  (209,21,'鼓楼这边哪家打印店还开着','要出两张a1，明早第一组评图。。','PUBLISHED',0,@seed_time - INTERVAL 310 MINUTE,@seed_time - INTERVAL 310 MINUTE),
  (210,11,'鼓楼有人捡到一本民诉吗','封皮上有咖啡印，里面夹了好几张打印的东西。可能在南园食堂也可能在教学楼，周四开卷要用😭','PUBLISHED',0,@seed_time - INTERVAL 24 MINUTE,@seed_time - INTERVAL 24 MINUTE),
  (211,23,'评教能改吗','两门课名字很像我把意见写到另一门下面去了。。。。','PUBLISHED',0,@seed_time - INTERVAL 62 MINUTE,@seed_time - INTERVAL 62 MINUTE);

INSERT INTO post_tags(post_id,tag,slot) VALUES
  (199,'GPT-Ada',0),
  (199,'具身智能',1),
  (200,'GPT-Ada',0),
  (200,'树洞',1),
  (200,'学医',2),
  (201,'GPT-Ada',0),
  (201,'机器人',1),
  (202,'GPT-Ada',0),
  (202,'计组',1),
  (202,'RISC-V',2),
  (204,'Voyager',0),
  (204,'GPT-Ada',1),
  (205,'摄影',0),
  (205,'南京',1),
  (206,'校报',0),
  (206,'AI',1),
  (207,'实习',0),
  (207,'苏州',1),
  (208,'期末周',0),
  (208,'模电',1),
  (209,'鼓楼',0),
  (209,'建筑',1),
  (210,'鼓楼',0),
  (210,'失物招领',1),
  (211,'评教',0);

INSERT INTO files(id,uploader_id,purpose,relative_path,file_name,content_type,size,created_at) VALUES
  (111,16,'POST','demo/thermo-files.png','thermo-files.png','image/png',23474,@seed_time - INTERVAL 19 MINUTE - INTERVAL 30 SECOND),
  (112,32,'POST','demo/entry-deadline.png','entry-deadline.png','image/png',38117,@seed_time - INTERVAL 41 MINUTE - INTERVAL 30 SECOND),
  (113,4,'POST','demo/pexels-2323201.jpg','pexels-2323201.jpg','image/jpeg',88007,@seed_time - INTERVAL 715 MINUTE - INTERVAL 30 SECOND),
  (114,12,'POST','demo/course-review.png','course-review.png','image/png',24667,@seed_time - INTERVAL 305 MINUTE - INTERVAL 30 SECOND),
  (115,22,'POST','demo/serial-log.png','serial-log.png','image/png',63588,@seed_time - INTERVAL 861 MINUTE - INTERVAL 30 SECOND),
  (116,19,'POST','demo/xianlin-detour.png','xianlin-detour.png','image/png',785860,@seed_time - INTERVAL 3360 MINUTE - INTERVAL 30 SECOND),
  (117,21,'POST','demo/pexels-6615070.jpg','pexels-6615070.jpg','image/jpeg',55539,@seed_time - INTERVAL 1187 MINUTE - INTERVAL 30 SECOND),
  (118,36,'POST','demo/social-notes.png','social-notes.png','image/png',94194,@seed_time - INTERVAL 76 MINUTE - INTERVAL 30 SECOND),
  (119,6,'POST','demo/pexels-12174065.jpg','pexels-12174065.jpg','image/jpeg',103325,@seed_time - INTERVAL 2865 MINUTE - INTERVAL 30 SECOND),
  (120,25,'POST','demo/pexels-11488561.jpg','pexels-11488561.jpg','image/jpeg',97476,@seed_time - INTERVAL 782 MINUTE - INTERVAL 30 SECOND),
  (121,25,'POST','demo/pexels-13218790.jpg','pexels-13218790.jpg','image/jpeg',317578,@seed_time - INTERVAL 782 MINUTE - INTERVAL 30 SECOND),
  (122,43,'POST','demo/pexels-8848771.jpg','pexels-8848771.jpg','image/jpeg',100398,@seed_time - INTERVAL 398 MINUTE - INTERVAL 30 SECOND),
  (123,15,'POST','demo/slices.png','slices.png','image/png',21606,@seed_time - INTERVAL 1773 MINUTE - INTERVAL 30 SECOND),
  (124,9,'POST','demo/pexels-16639510.jpg','pexels-16639510.jpg','image/jpeg',87104,@seed_time - INTERVAL 1325 MINUTE - INTERVAL 30 SECOND),
  (125,22,'POST','demo/pexels-34228384.jpg','pexels-34228384.jpg','image/jpeg',93725,@seed_time - INTERVAL 2821 MINUTE - INTERVAL 30 SECOND),
  (126,34,'POST','demo/pexels-31061847.jpg','pexels-31061847.jpg','image/jpeg',85272,@seed_time - INTERVAL 3409 MINUTE - INTERVAL 30 SECOND),
  (127,13,'POST','demo/pexels-5805490.jpg','pexels-5805490.jpg','image/jpeg',204395,@seed_time - INTERVAL 4558 MINUTE - INTERVAL 30 SECOND),
  (128,6,'POST','demo/pexels-3837743.jpg','pexels-3837743.jpg','image/jpeg',73919,@seed_time - INTERVAL 4690 MINUTE - INTERVAL 30 SECOND),
  (129,25,'POST','demo/pexels-6271391.jpg','pexels-6271391.jpg','image/jpeg',108213,@seed_time - INTERVAL 15010 MINUTE - INTERVAL 30 SECOND),
  (130,22,'POST','demo/pexels-33194947.jpg','pexels-33194947.jpg','image/jpeg',291983,@seed_time - INTERVAL 6022 MINUTE - INTERVAL 30 SECOND),
  (131,36,'POST','demo/pexels-35173632.jpg','pexels-35173632.jpg','image/jpeg',154415,@seed_time - INTERVAL 1480 MINUTE - INTERVAL 30 SECOND),
  (132,4,'POST','demo/course-dates.png','course-dates.png','image/png',35468,@seed_time - INTERVAL 141 MINUTE - INTERVAL 30 SECOND),
  (133,24,'POST','demo/pexels-36121158.jpg','pexels-36121158.jpg','image/jpeg',117184,@seed_time - INTERVAL 187 MINUTE - INTERVAL 30 SECOND),
  (134,13,'POST','demo/layout.png','layout.png','image/png',17102,@seed_time - INTERVAL 4598 MINUTE - INTERVAL 30 SECOND),
  (135,31,'POST','demo/pexels-3945697.jpg','pexels-3945697.jpg','image/jpeg',44845,@seed_time - INTERVAL 3318 MINUTE - INTERVAL 30 SECOND),
  (136,19,'POST','demo/pexels-7529339.jpg','pexels-7529339.jpg','image/jpeg',45094,@seed_time - INTERVAL 568 MINUTE - INTERVAL 30 SECOND),
  (137,17,'POST','demo/ijepa-fig3.png','ijepa-fig3.png','image/png',162905,@seed_time - INTERVAL 183 MINUTE - INTERVAL 30 SECOND),
  (138,4,'POST','demo/pexels-965343.jpg','pexels-965343.jpg','image/jpeg',46926,@seed_time - INTERVAL 63 MINUTE - INTERVAL 30 SECOND),
  (139,23,'POST','demo/notes-plan.png','notes-plan.png','image/png',67092,@seed_time - INTERVAL 841 MINUTE - INTERVAL 30 SECOND),
  (140,9,'POST','demo/pexels-34222121.jpg','pexels-34222121.jpg','image/jpeg',174154,@seed_time - INTERVAL 201 MINUTE - INTERVAL 30 SECOND),
  (141,34,'POST','demo/pexels-5691664.jpg','pexels-5691664.jpg','image/jpeg',59823,@seed_time - INTERVAL 93 MINUTE - INTERVAL 30 SECOND),
  (142,3,'POST','demo/pexels-4792717.jpg','pexels-4792717.jpg','image/jpeg',64383,@seed_time - INTERVAL 620 MINUTE - INTERVAL 30 SECOND),
  (143,39,'POST','demo/pexels-12849432.jpg','pexels-12849432.jpg','image/jpeg',117878,@seed_time - INTERVAL 9 MINUTE - INTERVAL 30 SECOND),
  (144,39,'POST','demo/pexels-215275.jpg','pexels-215275.jpg','image/jpeg',187708,@seed_time - INTERVAL 9 MINUTE - INTERVAL 30 SECOND),
  (145,17,'POST','demo/accuracy.png','accuracy.png','image/png',48148,@seed_time - INTERVAL 1247 MINUTE - INTERVAL 30 SECOND),
  (146,6,'POST','demo/pexels-7602601.jpg','pexels-7602601.jpg','image/jpeg',38228,@seed_time - INTERVAL 1496 MINUTE - INTERVAL 30 SECOND),
  (147,14,'POST','demo/pexels-6370358.jpg','pexels-6370358.jpg','image/jpeg',52439,@seed_time - INTERVAL 1770 MINUTE - INTERVAL 30 SECOND),
  (148,2,'POST','demo/schedules.png','schedules.png','image/png',62371,@seed_time - INTERVAL 3245 MINUTE - INTERVAL 30 SECOND),
  (149,31,'POST','demo/pexels-6052307.jpg','pexels-6052307.jpg','image/jpeg',121654,@seed_time - INTERVAL 10295 MINUTE - INTERVAL 30 SECOND),
  (150,6,'POST','demo/incline.png','incline.png','image/png',50945,@seed_time - INTERVAL 70 MINUTE - INTERVAL 30 SECOND),
  (151,12,'POST','demo/pexels-19021561.jpg','pexels-19021561.jpg','image/jpeg',144378,@seed_time - INTERVAL 437 MINUTE - INTERVAL 30 SECOND),
  (152,13,'POST','demo/voyager-vase.webp','voyager-vase.webp','image/webp',119278,@seed_time - INTERVAL 38 MINUTE - INTERVAL 30 SECOND),
  (153,34,'POST','demo/voyager-riscv.webp','voyager-riscv.webp','image/webp',78876,@seed_time - INTERVAL 94 MINUTE - INTERVAL 30 SECOND),
  (154,25,'POST','demo/pexels-414612.jpg','pexels-414612.jpg','image/jpeg',118458,@seed_time - INTERVAL 27 MINUTE - INTERVAL 30 SECOND);

INSERT INTO post_files(post_id,file_id,sort_order) VALUES
  (6,111,0),
  (9,112,0),
  (16,113,0),
  (23,114,0),
  (25,115,0),
  (29,116,0),
  (34,117,0),
  (36,118,0),
  (38,119,0),
  (39,120,0),
  (39,121,1),
  (44,122,0),
  (45,123,0),
  (57,124,0),
  (60,125,0),
  (64,126,0),
  (72,127,0),
  (78,128,0),
  (83,129,0),
  (91,130,0),
  (97,131,0),
  (99,132,0),
  (102,133,0),
  (103,134,0),
  (107,135,0),
  (109,136,0),
  (112,137,0),
  (114,138,0),
  (116,139,0),
  (119,140,0),
  (124,141,0),
  (129,142,0),
  (134,143,0),
  (134,144,1),
  (136,145,0),
  (138,146,0),
  (141,147,0),
  (149,148,0),
  (160,149,0),
  (178,150,0),
  (185,151,0),
  (201,152,0),
  (202,153,0),
  (205,154,0);

INSERT INTO replies(id,post_id,author_id,parent_reply_id,root_reply_id,content,created_at) VALUES
  (301,1,3,NULL,NULL,'我今天坐的那张长桌，底下有个开关，得弯腰看',@seed_time - INTERVAL 6162 MINUTE),
  (302,1,2,301,301,'！！一直以为是坏的',@seed_time - INTERVAL 4868 MINUTE),
  (303,1,5,NULL,NULL,'方向是不是反了，我从电梯出来窗在右边啊',@seed_time - INTERVAL 3846 MINUTE),
  (304,1,2,303,303,'我坐在里面朝门画的，你把手机转半圈',@seed_time - INTERVAL 3038 MINUTE),
  (305,2,14,NULL,NULL,'想要 请看下私信',@seed_time - INTERVAL 295 MINUTE),
  (306,2,28,NULL,NULL,'单收下册行不',@seed_time - INTERVAL 159 MINUTE),
  (307,2,10,306,306,'前面同学两本都要了 sry',@seed_time - INTERVAL 124 MINUTE),
  (308,5,26,NULL,NULL,'我打算等出分了',@seed_time - INTERVAL 24 MINUTE),
  (309,5,12,NULL,NULL,'在复习期末',@seed_time - INTERVAL 20 MINUTE),
  (310,5,27,308,308,'我昨天没忍住看了道大题 现在有点后悔',@seed_time - INTERVAL 9 MINUTE),
  (313,6,25,NULL,NULL,'马一下',@seed_time - INTERVAL 15 MINUTE),
  (314,6,16,NULL,NULL,'手机上搜「以下是笔者」能跳到那层',@seed_time - INTERVAL 7 MINUTE),
  (318,7,29,NULL,NULL,'是',@seed_time - INTERVAL 26 MINUTE),
  (319,7,10,NULL,NULL,'不知道 我的一半答案都是B',@seed_time - INTERVAL 21 MINUTE),
  (320,7,18,319,319,'我也有一套全是b的！还以为是我prompt的问题',@seed_time - INTERVAL 10 MINUTE),
  (322,8,10,NULL,NULL,'哈哈哈哈哈我也是',@seed_time - INTERVAL 385 MINUTE),
  (323,8,33,NULL,NULL,'全程拼音',@seed_time - INTERVAL 380 MINUTE),
  (324,8,24,NULL,NULL,'我写的matchmaker 后面红线不会写了',@seed_time - INTERVAL 233 MINUTE),
  (326,9,34,NULL,NULL,'我们交的横版',@seed_time - INTERVAL 33 MINUTE),
  (327,9,32,326,326,'好嘞',@seed_time - INTERVAL 24 MINUTE),
  (330,10,19,NULL,NULL,'早上几点得起啊这',@seed_time - INTERVAL 147 MINUTE),
  (331,10,39,330,330,'六点多吧',@seed_time - INTERVAL 110 MINUTE),
  (332,10,4,NULL,NULL,'我上一份差不多这个距离，坚持了两周辞了',@seed_time - INTERVAL 9 MINUTE),
  (333,12,17,NULL,NULL,'我也觉得 昨晚开着让它自己改了一会儿 没看住',@seed_time - INTERVAL 122 MINUTE),
  (336,13,38,NULL,NULL,'食堂那个绿的是韭菜',@seed_time - INTERVAL 266 MINUTE),
  (337,14,37,NULL,NULL,'书架要了 能留到明晚吗',@seed_time - INTERVAL 328 MINUTE),
  (338,14,26,337,337,'行',@seed_time - INTERVAL 259 MINUTE),
  (339,14,29,NULL,NULL,'只要肖四能拿吗',@seed_time - INTERVAL 205 MINUTE),
  (340,14,26,339,339,'可以，里面有张蓝色的便签帮我抽出来留着',@seed_time - INTERVAL 162 MINUTE),
  (341,14,37,337,337,'不好意思我室友有了 让给楼下',@seed_time - INTERVAL 128 MINUTE),
  (342,14,30,341,337,'排一下书架',@seed_time - INTERVAL 101 MINUTE),
  (343,14,26,342,337,'来吧',@seed_time - INTERVAL 80 MINUTE),
  (344,15,3,NULL,NULL,'作业要求写没写',@seed_time - INTERVAL 267 MINUTE),
  (345,15,34,344,344,'没写 要有一定工作量',@seed_time - INTERVAL 107 MINUTE),
  (346,15,17,NULL,NULL,'那你们可以都试下啊 刚好多一组对比',@seed_time - INTERVAL 6 MINUTE),
  (348,16,7,NULL,NULL,'什么口味',@seed_time - INTERVAL 565 MINUTE),
  (349,16,4,348,348,'想吃草莓的 也可以换',@seed_time - INTERVAL 446 MINUTE),
  (350,16,24,349,348,'草莓可以',@seed_time - INTERVAL 353 MINUTE),
  (351,16,7,349,348,'算我一个！',@seed_time - INTERVAL 278 MINUTE),
  (352,18,2,NULL,NULL,'本科的通知上写的是1月8号下午五点',@seed_time - INTERVAL 246 MINUTE),
  (353,18,4,NULL,NULL,'11号十点才开始选，排得出来也不一定选得上',@seed_time - INTERVAL 194 MINUTE),
  (354,18,8,353,353,'那我先说三天吧',@seed_time - INTERVAL 153 MINUTE),
  (355,19,6,NULL,NULL,'去年我们考完凑的那份吗？背面两道证明，文件名带补档',@seed_time - INTERVAL 514 MINUTE),
  (356,19,15,355,355,'找到了！！补档居然在精华消息里',@seed_time - INTERVAL 406 MINUTE),
  (357,19,26,NULL,NULL,'蹲下有解析的吗',@seed_time - INTERVAL 320 MINUTE),
  (358,19,15,357,357,'我把我做的先写在楼下，第二问不一定对',@seed_time - INTERVAL 253 MINUTE),
  (359,19,15,358,357,'先证两个特征子空间交只有零向量，再看维数之和',@seed_time - INTERVAL 200 MINUTE),
  (361,21,9,NULL,NULL,'后座那种对吧',@seed_time - INTERVAL 180 MINUTE),
  (362,21,6,361,361,'嗯 不挂车把的',@seed_time - INTERVAL 150 MINUTE),
  (363,22,13,NULL,NULL,'扫雷',@seed_time - INTERVAL 381 MINUTE),
  (364,22,33,NULL,NULL,'杀戮尖塔',@seed_time - INTERVAL 301 MINUTE),
  (365,22,37,364,364,'你这是要我挂科',@seed_time - INTERVAL 238 MINUTE),
  (366,23,23,NULL,NULL,'谢谢提醒，我还有门短课忘了',@seed_time - INTERVAL 241 MINUTE),
  (367,24,18,NULL,NULL,'0',@seed_time - INTERVAL 99 MINUTE),
  (368,24,11,NULL,NULL,'0',@seed_time - INTERVAL 56 MINUTE),
  (369,24,4,NULL,NULL,'用学校的够了',@seed_time - INTERVAL 47 MINUTE),
  (370,24,28,369,369,'学校的在哪进啊',@seed_time - INTERVAL 43 MINUTE),
  (371,25,13,NULL,NULL,'有可能是定时刷新，不管有没有数据都会把上次的值写进去',@seed_time - INTERVAL 680 MINUTE),
  (372,25,22,371,371,'是有个定时器，刚刚去看了下',@seed_time - INTERVAL 537 MINUTE),
  (373,25,3,372,371,'看看断开的时候清没清缓存',@seed_time - INTERVAL 425 MINUTE),
  (374,25,22,373,371,'没清，已经改了 谢谢',@seed_time - INTERVAL 335 MINUTE),
  (375,26,33,NULL,NULL,'我戴耳机听听，发我',@seed_time - INTERVAL 119 MINUTE),
  (378,28,4,NULL,NULL,'求一个不含剧透的评价 值不值得去看IMAX',@seed_time - INTERVAL 1136 MINUTE),
  (379,28,24,378,378,'我觉得值得，别买头三排',@seed_time - INTERVAL 897 MINUTE),
  (380,29,9,NULL,NULL,'保卫处通知说东门西门正常开',@seed_time - INTERVAL 3282 MINUTE),
  (381,30,20,NULL,NULL,'可以就先聊晚饭呀',@seed_time - INTERVAL 585 MINUTE),
  (382,30,35,NULL,NULL,'我爸给我发了条鱼，说这两天钓的等我回家吃。咱先回家',@seed_time - INTERVAL 462 MINUTE),
  (383,31,4,NULL,NULL,'救命 我光看文字都在扣脚',@seed_time - INTERVAL 1988 MINUTE),
  (386,33,18,NULL,NULL,'先投实习吧，好几家是按周约面，等你放假刚好去',@seed_time - INTERVAL 324 MINUTE),
  (387,34,14,NULL,NULL,'我抽屉还有半张 够吗',@seed_time - INTERVAL 938 MINUTE),
  (388,34,21,387,387,'够了我来拿',@seed_time - INTERVAL 741 MINUTE),
  (389,35,20,NULL,NULL,'我交了一个表，写了工具、用在哪几节、具体改了一段什么。老师说行',@seed_time - INTERVAL 2678 MINUTE),
  (390,35,8,389,389,'我们要求另交原稿，看各班要求吧',@seed_time - INTERVAL 2116 MINUTE),
  (391,35,10,390,389,'问完了，交前后两个版本，附一页说明',@seed_time - INTERVAL 1671 MINUTE),
  (392,36,18,NULL,NULL,'我有手写的可以吗',@seed_time - INTERVAL 52 MINUTE),
  (394,38,16,NULL,NULL,'我有个屏幕缺一小段的，借你不要钱',@seed_time - INTERVAL 2263 MINUTE),
  (395,38,6,394,394,'我想了想还是算了哈哈，6和8已经够难分了',@seed_time - INTERVAL 1788 MINUTE),
  (396,39,5,NULL,NULL,'连着几张都有的那条可以先排掉',@seed_time - INTERVAL 618 MINUTE),
  (397,40,4,NULL,NULL,'从我发现有人把体育也算进那个表之后',@seed_time - INTERVAL 199 MINUTE),
  (398,40,20,NULL,NULL,'开始投简历之后',@seed_time - INTERVAL 157 MINUTE),
  (399,40,39,398,398,'投简历又要填排名了 哎',@seed_time - INTERVAL 124 MINUTE),
  (400,42,31,NULL,NULL,'把电脑包先放下',@seed_time - INTERVAL 257 MINUTE),
  (401,43,3,NULL,NULL,'先问组里，别自己掏钱租，断了要会从中间续',@seed_time - INTERVAL 4171 MINUTE),
  (402,45,6,NULL,NULL,'你俩做的就不是一道题啊',@seed_time - INTERVAL 1401 MINUTE),
  (403,45,16,NULL,NULL,'最好把题目原话发下',@seed_time - INTERVAL 1107 MINUTE),
  (404,45,15,403,403,'翻到书了，原话是在线段上任取两点，应该按A算',@seed_time - INTERVAL 874 MINUTE),
  (406,48,10,NULL,NULL,'不要去搜了 我连题目都记串了',@seed_time - INTERVAL 2387 MINUTE),
  (407,49,24,NULL,NULL,'试试商场过年临时的，我去年负责给小孩装玩具电池',@seed_time - INTERVAL 1606 MINUTE),
  (408,51,5,NULL,NULL,'记得上面留孔啊',@seed_time - INTERVAL 33 MINUTE),
  (409,51,12,NULL,NULL,'我要两个！',@seed_time - INTERVAL 16 MINUTE),
  (410,52,31,NULL,NULL,'哪家',@seed_time - INTERVAL 1755 MINUTE),
  (411,52,33,410,410,'上次你说炒面太油的那家',@seed_time - INTERVAL 1387 MINUTE),
  (412,53,9,NULL,NULL,'第二张，球还在框里',@seed_time - INTERVAL 3500 MINUTE),
  (413,54,2,NULL,NULL,'我上次印社刊那家可以，纸厚点好看',@seed_time - INTERVAL 3775 MINUTE),
  (414,54,25,413,413,'是西门那家吗',@seed_time - INTERVAL 2983 MINUTE),
  (415,54,2,414,413,'嗯 白卡我这里还剩一包',@seed_time - INTERVAL 2356 MINUTE),
  (416,56,20,NULL,NULL,'第三张，字小一点',@seed_time - INTERVAL 5799 MINUTE),
  (417,56,10,NULL,NULL,'第四张像高中语文必修三',@seed_time - INTERVAL 4582 MINUTE),
  (418,57,13,NULL,NULL,'想试试！我车胎有点宽',@seed_time - INTERVAL 1047 MINUTE),
  (420,59,38,NULL,NULL,'先问一句 哪张',@seed_time - INTERVAL 9322 MINUTE),
  (421,59,31,420,420,'想放暗涌那张',@seed_time - INTERVAL 7364 MINUTE),
  (422,59,24,421,420,'玩具？有兴趣',@seed_time - INTERVAL 5818 MINUTE),
  (423,60,31,NULL,NULL,'先把不用的通道静音，来彩排我教你',@seed_time - INTERVAL 2229 MINUTE),
  (424,61,17,NULL,NULL,'我放宿舍了，回家用老笔记本',@seed_time - INTERVAL 4345 MINUTE),
  (425,63,3,NULL,NULL,'你是不是开了好几个目录',@seed_time - INTERVAL 456 MINUTE),
  (427,65,6,NULL,NULL,'可以啊 我刚好有一筐',@seed_time - INTERVAL 1214 MINUTE),
  (428,66,24,NULL,NULL,'想要15和16',@seed_time - INTERVAL 3644 MINUTE),
  (430,68,7,NULL,NULL,'能，我上周就买了一枝，老板还给扎了个蝴蝶结',@seed_time - INTERVAL 7217 MINUTE),
  (432,70,9,NULL,NULL,'你先周末走完一趟紫金山再说',@seed_time - INTERVAL 10178 MINUTE),
  (433,70,26,432,432,'那就先紫金山 有没有一起的',@seed_time - INTERVAL 8041 MINUTE),
  (434,71,10,NULL,NULL,'看你当时拍的照片有页眉没',@seed_time - INTERVAL 4163 MINUTE),
  (435,72,3,NULL,NULL,'旧线留着 我想看看',@seed_time - INTERVAL 3601 MINUTE),
  (436,73,23,NULL,NULL,'我还会把笑声标上去 有些话笑着说完全是另一个意思',@seed_time - INTERVAL 4862 MINUTE),
  (437,74,34,NULL,NULL,'我还有张没贴，给你',@seed_time - INTERVAL 10836 MINUTE),
  (438,75,33,NULL,NULL,'你俩还是先吃点东西吧',@seed_time - INTERVAL 98 MINUTE),
  (439,77,18,NULL,NULL,'直接问是不是在等你确认入职时间吧',@seed_time - INTERVAL 172 MINUTE),
  (440,79,23,NULL,NULL,'这学期选的艺术实践，每周交，下课要排队给老师看',@seed_time - INTERVAL 7359 MINUTE),
  (441,82,20,NULL,NULL,'地方志阅览室问过没',@seed_time - INTERVAL 5618 MINUTE),
  (442,85,3,NULL,NULL,'我只让它画图标 箭头自己拉',@seed_time - INTERVAL 3105 MINUTE),
  (443,85,34,NULL,NULL,'draw.io，后面要改方便点',@seed_time - INTERVAL 2453 MINUTE),
  (444,86,25,NULL,NULL,'先试试让背景离花远一点',@seed_time - INTERVAL 9881 MINUTE),
  (445,88,10,NULL,NULL,'买不写日期的，下一次翻开还是昨天',@seed_time - INTERVAL 3895 MINUTE),
  (446,91,13,NULL,NULL,'先把那块电源板焊完吧',@seed_time - INTERVAL 4757 MINUTE),
  (447,92,7,NULL,NULL,'直接问同学寒假回家空不空。我上一年住的师姐那间',@seed_time - INTERVAL 728 MINUTE),
  (448,93,2,NULL,NULL,'第一本是精装吗',@seed_time - INTERVAL 1053 MINUTE),
  (449,93,10,448,448,'我回去看看',@seed_time - INTERVAL 832 MINUTE),
  (450,95,15,NULL,NULL,'别抄会的，尤其是那种你闭着眼都会写的定义',@seed_time - INTERVAL 562 MINUTE),
  (451,95,6,NULL,NULL,'我一般抄一道自己错过好几次的例题',@seed_time - INTERVAL 444 MINUTE),
  (452,95,16,451,451,'试了，发现光这类题就能写三张',@seed_time - INTERVAL 351 MINUTE),
  (453,98,20,NULL,NULL,'我现在先去图书馆搜，搜完把 PDF 扔回去让它找原句',@seed_time - INTERVAL 165 MINUTE),
  (454,98,2,NULL,NULL,'它上次给我编了个译者 我还查了半小时人家生平',@seed_time - INTERVAL 130 MINUTE),
  (455,99,8,NULL,NULL,'收了 感谢',@seed_time - INTERVAL 93 MINUTE),
  (456,100,14,NULL,NULL,'先把你那份PDF导出来看看多大吧 我上次传了二十分钟',@seed_time - INTERVAL 1870 MINUTE),
  (458,103,22,NULL,NULL,'我们只要两个小圆片能塞下不',@seed_time - INTERVAL 3632 MINUTE),
  (459,103,13,458,458,'可以，尺寸给一下',@seed_time - INTERVAL 2870 MINUTE),
  (460,104,18,NULL,NULL,'我这边仙林一直是仙灵',@seed_time - INTERVAL 638 MINUTE),
  (461,105,35,NULL,NULL,'我也英语一，你想说的话我听',@seed_time - INTERVAL 3082 MINUTE),
  (462,107,38,NULL,NULL,'收，周二排练的时候带来行吗',@seed_time - INTERVAL 2621 MINUTE),
  (464,109,25,NULL,NULL,'我周五只看见了小䴙䴘，不过潜水也好玩',@seed_time - INTERVAL 449 MINUTE);

INSERT INTO replies(id,post_id,author_id,parent_reply_id,root_reply_id,content,created_at) VALUES
  (143,111,6,NULL,NULL,'我有俩，一把手胶掉渣一把线松了 你挑吧',@seed_time - INTERVAL 514 MINUTE),
  (144,111,15,NULL,NULL,'先别买啊，我们第一节课老师推了一车拍出来',@seed_time - INTERVAL 473 MINUTE),
  (145,111,29,144,144,'好！那我先去上一次看看',@seed_time - INTERVAL 421 MINUTE),
  (146,112,3,NULL,NULL,'先把I-JEPA过一遍吧',@seed_time - INTERVAL 170 MINUTE),
  (147,112,42,NULL,NULL,'啊？前几天就看到有人跑了',@seed_time - INTERVAL 161 MINUTE),
  (148,112,34,147,147,'有个是别人复现的',@seed_time - INTERVAL 155 MINUTE),
  (149,112,17,146,146,'嗯嗯在看了，图3里那几个框是每次随机选还是有固定位置的？',@seed_time - INTERVAL 145 MINUTE),
  (150,112,15,NULL,NULL,'这就是那个I’ve solved JEPA吗',@seed_time - INTERVAL 121 MINUTE),
  (151,112,32,150,150,'对',@seed_time - INTERVAL 110 MINUTE),
  (152,112,42,148,147,'我去看了眼还真是，之前收藏的那个不是这个',@seed_time - INTERVAL 72 MINUTE),
  (153,112,17,NULL,NULL,'有群的话拉我下谢谢',@seed_time - INTERVAL 63 MINUTE),
  (159,114,21,NULL,NULL,'能竖吗',@seed_time - INTERVAL 60 MINUTE),
  (160,114,4,159,159,'原装底座不行，后面有四个螺丝孔',@seed_time - INTERVAL 58 MINUTE),
  (161,114,36,NULL,NULL,'还有吗 160的话晚饭前能拿',@seed_time - INTERVAL 52 MINUTE),
  (162,114,4,161,161,'看下私信',@seed_time - INTERVAL 46 MINUTE),
  (163,114,11,NULL,NULL,'排一个，楼上鸽了喊我',@seed_time - INTERVAL 28 MINUTE),
  (164,114,4,163,163,'暂定了，出了我改标题',@seed_time - INTERVAL 15 MINUTE),
  (165,115,13,NULL,NULL,'我们导也在',@seed_time - INTERVAL 276 MINUTE),
  (166,115,2,165,165,'真的假的',@seed_time - INTERVAL 172 MINUTE),
  (167,115,13,166,165,'他说他在 我也没见到截图啊',@seed_time - INTERVAL 146 MINUTE),
  (168,115,4,NULL,NULL,'从头到尾只看过那几张长图',@seed_time - INTERVAL 101 MINUTE),
  (169,115,34,NULL,NULL,'有人有全的吗',@seed_time - INTERVAL 59 MINUTE),
  (170,115,22,169,169,'同求，别发压缩过的，放大了全是糊的',@seed_time - INTERVAL 58 MINUTE),
  (177,116,43,NULL,NULL,'蹲蹲 我今天也要看完概统',@seed_time - INTERVAL 764 MINUTE),
  (178,116,23,NULL,NULL,'先去吃饭了',@seed_time - INTERVAL 615 MINUTE),
  (179,116,43,178,178,'姐妹看完没',@seed_time - INTERVAL 560 MINUTE),
  (183,117,37,NULL,NULL,'我7点08的 赶得上不',@seed_time - INTERVAL 130 MINUTE),
  (184,117,32,183,183,'你这个有点悬，我们最早那班七点五十',@seed_time - INTERVAL 119 MINUTE),
  (185,117,42,NULL,NULL,'8:13 就一个书包',@seed_time - INTERVAL 87 MINUTE),
  (186,117,32,185,185,'私了',@seed_time - INTERVAL 78 MINUTE),
  (187,118,11,NULL,NULL,'往珠江路走几步有家卖小碗菜的',@seed_time - INTERVAL 150 MINUTE),
  (188,118,14,NULL,NULL,'南园门口烤鸭饭我可以连吃三天',@seed_time - INTERVAL 135 MINUTE),
  (189,118,7,188,188,'烤鸭饭已经是我上周的全部晚饭了',@seed_time - INTERVAL 127 MINUTE),
  (190,118,4,NULL,NULL,'我也一个人，要不拼两个菜？',@seed_time - INTERVAL 71 MINUTE),
  (191,118,7,190,190,'可以！周四我不值班',@seed_time - INTERVAL 44 MINUTE),
  (192,119,13,NULL,NULL,'有个捷安特老款，篮子有点歪，锁钥匙只剩一把',@seed_time - INTERVAL 196 MINUTE),
  (193,119,9,192,192,'多少出',@seed_time - INTERVAL 191 MINUTE),
  (194,119,13,193,192,'120，后胎刚补的',@seed_time - INTERVAL 179 MINUTE),
  (195,119,6,NULL,NULL,'那个车筐你还要么',@seed_time - INTERVAL 164 MINUTE),
  (196,119,9,195,195,'给我留一下！等试了车再来',@seed_time - INTERVAL 141 MINUTE),
  (197,120,25,NULL,NULL,'拿图找点，找不到就跟着前面的人跑',@seed_time - INTERVAL 210 MINUTE),
  (198,120,19,197,197,'别 我们上次跟着一个夜跑的大哥跑出去了',@seed_time - INTERVAL 196 MINUTE),
  (199,120,43,198,197,'笑死',@seed_time - INTERVAL 190 MINUTE),
  (200,120,15,NULL,NULL,'不同人点位顺序不一定一样，跟我选网球吧 一学期都在捡球',@seed_time - INTERVAL 166 MINUTE),
  (201,120,27,200,200,'网球没抽中😇',@seed_time - INTERVAL 130 MINUTE),
  (204,122,5,NULL,NULL,'你怎么不换个轮子',@seed_time - INTERVAL 318 MINUTE),
  (205,122,2,204,204,'轮子把下面一块塑料也带走了😭',@seed_time - INTERVAL 314 MINUTE),
  (206,122,10,NULL,NULL,'有个薄荷绿的 50，拉杆第二档有时候卡，要的话我下课推出来',@seed_time - INTERVAL 300 MINUTE),
  (207,122,2,206,206,'可！看私信',@seed_time - INTERVAL 298 MINUTE),
  (208,122,12,NULL,NULL,'你借来拖箱子的露营车还要续吗',@seed_time - INTERVAL 260 MINUTE),
  (209,122,2,208,208,'不用啦，已经有人接了',@seed_time - INTERVAL 234 MINUTE),
  (210,123,41,NULL,NULL,'啊啊是弹小情歌那个吗',@seed_time - INTERVAL 328 MINUTE),
  (211,123,8,210,210,'对的！',@seed_time - INTERVAL 312 MINUTE),
  (212,123,31,NULL,NULL,'想起我第一次街演，台下唯一的观众是等外卖的',@seed_time - INTERVAL 261 MINUTE),
  (213,123,38,212,212,'他听了多久',@seed_time - INTERVAL 189 MINUTE),
  (214,123,31,213,212,'一首半，外卖到了他还听到副歌结束再走的',@seed_time - INTERVAL 133 MINUTE),
  (215,124,32,NULL,NULL,'我补胎包里好像有',@seed_time - INTERVAL 88 MINUTE),
  (216,124,34,215,215,'下楼了',@seed_time - INTERVAL 81 MINUTE),
  (217,125,28,NULL,NULL,'邮件标题是不是 感谢你对我们的关注',@seed_time - INTERVAL 427 MINUTE),
  (218,125,30,217,217,'哈哈一字不差',@seed_time - INTERVAL 400 MINUTE),
  (219,125,4,NULL,NULL,'我暑假面的那个昨天才发，现在都冬天了',@seed_time - INTERVAL 354 MINUTE),
  (220,125,18,NULL,NULL,'抱一下，可以互看简历，我投的是用研',@seed_time - INTERVAL 214 MINUTE),
  (221,126,38,NULL,NULL,'有谱吗 可以试试',@seed_time - INTERVAL 465 MINUTE),
  (222,126,31,221,221,'有！降了全音，原调唱不上去',@seed_time - INTERVAL 450 MINUTE),
  (223,126,44,NULL,NULL,'想听',@seed_time - INTERVAL 439 MINUTE),
  (224,126,33,NULL,NULL,'我能来拍吗',@seed_time - INTERVAL 212 MINUTE),
  (225,126,31,224,224,'来，给你留个不挡镜头的位置',@seed_time - INTERVAL 140 MINUTE),
  (226,127,19,NULL,NULL,'化学楼侧门蓝车车把上挂了一只，快去看看',@seed_time - INTERVAL 493 MINUTE),
  (227,127,16,226,226,'是我的！！谢谢你',@seed_time - INTERVAL 482 MINUTE),
  (228,128,10,NULL,NULL,'要',@seed_time - INTERVAL 568 MINUTE),
  (229,128,35,NULL,NULL,'看到最后一句突然有点想哭',@seed_time - INTERVAL 532 MINUTE),
  (230,128,20,229,229,'我当时也是，端着盘子坐了半天',@seed_time - INTERVAL 491 MINUTE),
  (231,128,23,NULL,NULL,'那答完就先歇会儿吧',@seed_time - INTERVAL 388 MINUTE),
  (232,129,17,NULL,NULL,'线我要！',@seed_time - INTERVAL 613 MINUTE),
  (233,129,22,NULL,NULL,'排线',@seed_time - INTERVAL 608 MINUTE),
  (234,129,3,232,232,'下课带过来给你，支架有人要不',@seed_time - INTERVAL 586 MINUTE),
  (235,129,13,NULL,NULL,'支架10收',@seed_time - INTERVAL 412 MINUTE),
  (236,129,3,235,235,'你先把我那把尖嘴钳还了',@seed_time - INTERVAL 362 MINUTE),
  (243,132,4,NULL,NULL,'有纸箱没，可以问水果店要一个',@seed_time - INTERVAL 810 MINUTE),
  (244,132,36,NULL,NULL,'我手里有个露营车 你什么时候用',@seed_time - INTERVAL 770 MINUTE),
  (245,132,21,244,244,'今晚来得及吗 私你了',@seed_time - INTERVAL 739 MINUTE),
  (246,134,19,NULL,NULL,'前面那只我也见过',@seed_time - INTERVAL 7 MINUTE),
  (247,134,35,NULL,NULL,'我只见过第二只',@seed_time - INTERVAL 4 MINUTE),
  (248,134,9,NULL,NULL,'不止，还有一只短尾巴的',@seed_time - INTERVAL 2 MINUTE),
  (249,135,4,NULL,NULL,'我也发了个六点半的，能合一起吗',@seed_time - INTERVAL 260 MINUTE),
  (250,135,11,249,249,'你几个人？',@seed_time - INTERVAL 247 MINUTE),
  (251,135,4,250,249,'目前只有我哈哈哈',@seed_time - INTERVAL 233 MINUTE),
  (252,135,11,251,249,'那正好 私',@seed_time - INTERVAL 209 MINUTE),
  (253,136,3,NULL,NULL,'训练集有增强没',@seed_time - INTERVAL 1239 MINUTE),
  (254,136,17,253,253,'有随机裁剪和翻转',@seed_time - INTERVAL 1232 MINUTE),
  (255,136,22,254,253,'那你把训练集也走一遍验证的流程测一下？记得eval',@seed_time - INTERVAL 1202 MINUTE),
  (256,136,17,255,253,'破案了 还有个随机擦除忘了关',@seed_time - INTERVAL 633 MINUTE),
  (257,137,8,NULL,NULL,'在南京听到方言真的会忍不住回头',@seed_time - INTERVAL 1186 MINUTE),
  (258,137,10,NULL,NULL,'我在食堂遇到一个，说着说着发现我俩高中隔壁班的',@seed_time - INTERVAL 957 MINUTE),
  (259,138,13,NULL,NULL,'几楼',@seed_time - INTERVAL 1478 MINUTE),
  (260,138,6,259,259,'六',@seed_time - INTERVAL 1471 MINUTE),
  (261,138,13,260,259,'告辞',@seed_time - INTERVAL 1464 MINUTE),
  (262,138,9,NULL,NULL,'我要，喊了我室友一起',@seed_time - INTERVAL 1431 MINUTE),
  (263,139,7,NULL,NULL,'我能分四个',@seed_time - INTERVAL 1577 MINUTE),
  (264,139,14,NULL,NULL,'+4',@seed_time - INTERVAL 1553 MINUTE),
  (265,139,4,NULL,NULL,'还剩几个我包了',@seed_time - INTERVAL 1549 MINUTE),
  (266,139,24,265,265,'好！到了一起下楼',@seed_time - INTERVAL 1502 MINUTE),
  (267,140,23,NULL,NULL,'都走到了，进去睡会吧',@seed_time - INTERVAL 1618 MINUTE),
  (268,141,40,NULL,NULL,'我看到有人拿去问门卫了，你去问问',@seed_time - INTERVAL 1750 MINUTE),
  (269,141,14,268,268,'刚去过 那是个镜头包🥲',@seed_time - INTERVAL 1717 MINUTE),
  (270,142,6,NULL,NULL,'有左手的吗',@seed_time - INTERVAL 2014 MINUTE),
  (271,142,43,270,270,'有个左手的，咋了',@seed_time - INTERVAL 2009 MINUTE),
  (272,142,6,271,270,'想练练接发，给我留个坑！',@seed_time - INTERVAL 2001 MINUTE),
  (274,144,16,NULL,NULL,'我们班说问任课老师，每个班要求好像不一样',@seed_time - INTERVAL 2298 MINUTE),
  (275,144,15,274,274,'问了 下节课统一说',@seed_time - INTERVAL 2180 MINUTE),
  (276,145,34,NULL,NULL,'8带线 65行不',@seed_time - INTERVAL 2388 MINUTE),
  (277,145,32,276,276,'可以 操场见',@seed_time - INTERVAL 2330 MINUTE),
  (280,147,2,NULL,NULL,'我有，下周考完给你行吗',@seed_time - INTERVAL 2802 MINUTE),
  (281,147,10,280,280,'不着急，你先考',@seed_time - INTERVAL 2790 MINUTE),
  (282,149,3,NULL,NULL,'哪一章的',@seed_time - INTERVAL 3220 MINUTE),
  (283,149,2,282,282,'事务，最后两页讲义',@seed_time - INTERVAL 3211 MINUTE),
  (284,149,17,283,282,'我上学期考了，建议别赌',@seed_time - INTERVAL 3190 MINUTE),
  (285,149,23,NULL,NULL,'下次自习一起看吧 我也不会',@seed_time - INTERVAL 3053 MINUTE),
  (286,149,2,285,285,'好 我周末有空',@seed_time - INTERVAL 3010 MINUTE),
  (288,151,15,NULL,NULL,'有目标有过程有量化指标 我觉得能讲',@seed_time - INTERVAL 3717 MINUTE),
  (289,152,33,NULL,NULL,'同一家店怎么每个帖子报的价不一样啊',@seed_time - INTERVAL 4036 MINUTE),
  (290,152,44,289,289,'看纸和装订，骑马钉便宜点',@seed_time - INTERVAL 4002 MINUTE),
  (291,153,10,NULL,NULL,'收到，我会迟十分钟',@seed_time - INTERVAL 4220 MINUTE),
  (292,157,27,NULL,NULL,'有没有可能我正好在赶早八',@seed_time - INTERVAL 6320 MINUTE),
  (293,157,5,292,292,'那先去上课哈哈哈',@seed_time - INTERVAL 6300 MINUTE),
  (294,158,22,NULL,NULL,'还在吗',@seed_time - INTERVAL 6815 MINUTE),
  (295,158,3,294,294,'刚被同门抱走了',@seed_time - INTERVAL 6789 MINUTE),
  (296,159,12,NULL,NULL,'偶尔用的话可以来借我们的，周末要摆摊不外借',@seed_time - INTERVAL 8213 MINUTE),
  (297,160,38,NULL,NULL,'等一下 我找了两天',@seed_time - INTERVAL 10240 MINUTE),
  (298,160,31,297,297,'原来是你！下午给你带过去',@seed_time - INTERVAL 10107 MINUTE);

INSERT INTO replies(id,post_id,author_id,parent_reply_id,root_reply_id,content,created_at) VALUES
  (465,161,13,NULL,NULL,'你看下他电脑上在跑啥',@seed_time - INTERVAL 4509 MINUTE),
  (466,161,42,NULL,NULL,'我感觉跟我们做的不太沾边',@seed_time - INTERVAL 4246 MINUTE),
  (467,161,32,465,465,'你们去年做的那个有录屏吗',@seed_time - INTERVAL 1673 MINUTE),
  (468,161,34,NULL,NULL,'学校内网你得说哪个校区',@seed_time - INTERVAL 1377 MINUTE),
  (472,162,39,NULL,NULL,'我也翻到这一条了',@seed_time - INTERVAL 707 MINUTE),
  (473,162,5,NULL,NULL,'求问方便转载到院刊吗',@seed_time - INTERVAL 643 MINUTE),
  (474,162,19,473,473,'直接贴官网吧 我也没搞懂',@seed_time - INTERVAL 210 MINUTE),
  (475,162,7,NULL,NULL,'里面还有个鲨鱼的 我们选修课有组讲这个',@seed_time - INTERVAL 55 MINUTE),
  (478,163,37,NULL,NULL,'https://math.mit.edu/~drew/alpoge-anon-claude/
看这页，41个陈述，拆出来59个定理，56是证明文件的数量',@seed_time - INTERVAL 482 MINUTE),
  (479,163,20,NULL,NULL,'跟openai那个是一起的吗',@seed_time - INTERVAL 457 MINUTE),
  (480,163,15,479,479,'不是 你那个是另一个',@seed_time - INTERVAL 443 MINUTE),
  (481,163,3,478,478,'这个网页我手机上往右拉了才发现还有一半',@seed_time - INTERVAL 210 MINUTE),
  (482,163,15,478,478,'谢谢！',@seed_time - INTERVAL 174 MINUTE),
  (485,164,17,NULL,NULL,'跑的是哪个配置？',@seed_time - INTERVAL 390 MINUTE),
  (486,164,34,485,485,'我把链接和配置私你',@seed_time - INTERVAL 22 MINUTE),
  (487,164,32,NULL,NULL,'显存多大',@seed_time - INTERVAL 11 MINUTE),
  (491,165,40,NULL,NULL,'我们这周五才讲，助教说提问可以中文',@seed_time - INTERVAL 127 MINUTE),
  (492,165,7,491,491,'好 谢谢！',@seed_time - INTERVAL 35 MINUTE),
  (495,166,15,NULL,NULL,'插眼',@seed_time - INTERVAL 46 MINUTE),
  (500,167,44,NULL,NULL,'导srt出来改',@seed_time - INTERVAL 235 MINUTE),
  (501,167,33,500,500,'好的 我试一下',@seed_time - INTERVAL 90 MINUTE),
  (505,168,10,NULL,NULL,'你看看pdf第一页有没有时间和作者',@seed_time - INTERVAL 59 MINUTE),
  (508,169,6,NULL,NULL,'你有锡的话我带烙铁来',@seed_time - INTERVAL 45 MINUTE),
  (509,169,22,508,508,'我有锡，私你了',@seed_time - INTERVAL 36 MINUTE),
  (514,170,39,NULL,NULL,'翻了下好像得找老板',@seed_time - INTERVAL 1613 MINUTE),
  (517,171,37,NULL,NULL,'有中文版吗',@seed_time - INTERVAL 1601 MINUTE),
  (527,174,15,NULL,NULL,'正常',@seed_time - INTERVAL 1647 MINUTE),
  (528,174,3,NULL,NULL,'你看下终端还有没有在动',@seed_time - INTERVAL 10 MINUTE),
  (530,175,32,NULL,NULL,'同蹲',@seed_time - INTERVAL 228 MINUTE),
  (537,178,13,NULL,NULL,'斜面上跑的是轮子吧 算理论值的时候考虑轮子转动了吗',@seed_time - INTERVAL 52 MINUTE),
  (538,178,22,NULL,NULL,'我们组十几',@seed_time - INTERVAL 48 MINUTE),
  (539,178,6,537,537,'没有，直接用的gsinθ，我再去翻下讲义',@seed_time - INTERVAL 34 MINUTE),
  (542,180,23,NULL,NULL,'我交给老师那份没删，引用到文章里的删了',@seed_time - INTERVAL 148 MINUTE),
  (544,181,3,NULL,NULL,'我们去年是自己讲',@seed_time - INTERVAL 45 MINUTE),
  (545,181,27,NULL,NULL,'哪个班',@seed_time - INTERVAL 38 MINUTE),
  (547,182,29,NULL,NULL,'先都转pdf',@seed_time - INTERVAL 926 MINUTE),
  (549,183,27,NULL,NULL,'现在期末都没考你当然看不懂408啊',@seed_time - INTERVAL 14 MINUTE),
  (550,183,42,NULL,NULL,'先找个暑期吧 暑假结束再决定也行',@seed_time - INTERVAL 12 MINUTE),
  (551,183,3,550,550,'暑假结束再开始复习我觉得有点晚了',@seed_time - INTERVAL 1 MINUTE),
  (553,185,16,NULL,NULL,'还有吗',@seed_time - INTERVAL 434 MINUTE),
  (554,185,12,553,553,'私',@seed_time - INTERVAL 413 MINUTE),
  (555,185,12,NULL,NULL,'没啦',@seed_time - INTERVAL 58 MINUTE),
  (560,189,6,NULL,NULL,'我们班发在课程平台的公告里',@seed_time - INTERVAL 991 MINUTE),
  (563,191,9,NULL,NULL,'80*40 右边有点起毛可以吗',@seed_time - INTERVAL 195 MINUTE),
  (564,191,13,563,563,'可以的 私了',@seed_time - INTERVAL 136 MINUTE),
  (568,193,14,NULL,NULL,'同一本书有什么关系',@seed_time - INTERVAL 288 MINUTE),
  (569,193,10,568,568,'主要是老师上课还专门提过她那篇，我当时请假了',@seed_time - INTERVAL 237 MINUTE),
  (571,194,26,NULL,NULL,'写你具体拿它做了什么呗',@seed_time - INTERVAL 138 MINUTE),
  (573,195,34,NULL,NULL,'群码好像换了 我拉你',@seed_time - INTERVAL 610 MINUTE),
  (574,195,32,573,573,'进去了 谢谢',@seed_time - INTERVAL 406 MINUTE),
  (638,196,3,NULL,NULL,'这两门都得上吗 还是二选一',@seed_time - INTERVAL 183 MINUTE),
  (639,196,42,NULL,NULL,'我会先上计组，我们那会os实验默认你会前面的东西',@seed_time - INTERVAL 167 MINUTE),
  (640,196,17,NULL,NULL,'我反而觉得计组不听课更痛苦。。尤其到后面',@seed_time - INTERVAL 130 MINUTE),
  (641,196,25,638,638,'两门都要上，另一个打算大三下再修',@seed_time - INTERVAL 8 MINUTE),
  (577,198,15,NULL,NULL,'算啊',@seed_time - INTERVAL 365 MINUTE),
  (578,198,3,NULL,NULL,'算不算跟能不能看懂有什么关系',@seed_time - INTERVAL 294 MINUTE),
  (579,198,20,578,578,'就是我也不知道怎么跟他解释了',@seed_time - INTERVAL 247 MINUTE),
  (580,198,37,NULL,NULL,'那得先定义下谁看懂算看懂',@seed_time - INTERVAL 28 MINUTE);

INSERT INTO replies(id,post_id,author_id,parent_reply_id,root_reply_id,content,created_at) VALUES
  (581,199,32,NULL,NULL,'笑死小红书网友说应该叫：错误的探索与拨乱反正',@seed_time - INTERVAL 6 MINUTE),
  (591,200,42,NULL,NULL,'我朋友也这么说',@seed_time - INTERVAL 15 MINUTE),
  (592,200,11,NULL,NULL,'背锅是可以的吗',@seed_time - INTERVAL 14 MINUTE),
  (600,201,22,NULL,NULL,'四次加起来73分钟 你再想想',@seed_time - INTERVAL 32 MINUTE),
  (601,201,13,600,600,'那个把断连的时间也算进去了啊',@seed_time - INTERVAL 22 MINUTE),
  (607,202,32,NULL,NULL,'我也在找，官网只有介绍',@seed_time - INTERVAL 83 MINUTE),
  (608,202,34,607,607,'想看看怎么跟 Spike 对拍的，课设卡这两天了',@seed_time - INTERVAL 61 MINUTE),
  (609,202,42,NULL,NULL,'同求',@seed_time - INTERVAL 50 MINUTE),
  (618,204,17,NULL,NULL,'同问，导师转了链接没说别的',@seed_time - INTERVAL 102 MINUTE),
  (619,204,2,NULL,NULL,'我也在等学院的消息',@seed_time - INTERVAL 22 MINUTE),
  (624,206,18,NULL,NULL,'剪映导字幕',@seed_time - INTERVAL 157 MINUTE),
  (625,206,29,NULL,NULL,'你问问你们老师，我之前是课题组给报了',@seed_time - INTERVAL 41 MINUTE),
  (626,206,5,625,625,'嗯我去问问',@seed_time - INTERVAL 5 MINUTE),
  (627,207,42,NULL,NULL,'说下 我没打算骗hr，到时候可能得开实习证明',@seed_time - INTERVAL 33 MINUTE),
  (632,209,36,NULL,NULL,'现在？',@seed_time - INTERVAL 286 MINUTE),
  (633,209,21,632,632,'打到了 已解决',@seed_time - INTERVAL 12 MINUTE),
  (634,210,40,NULL,NULL,'你是不是坐靠窗那排的',@seed_time - INTERVAL 21 MINUTE),
  (635,210,11,634,634,'对！私你了',@seed_time - INTERVAL 18 MINUTE),
  (636,211,28,NULL,NULL,'蹲',@seed_time - INTERVAL 37 MINUTE);

UPDATE posts SET pinned_reply_id=478 WHERE id=163;

UPDATE posts SET pinned_reply_id=226 WHERE id=127;
UPDATE posts SET pinned_reply_id=253 WHERE id=136;

UPDATE posts SET pinned_reply_id=301 WHERE id=1;
UPDATE posts SET pinned_reply_id=352 WHERE id=18;
UPDATE posts SET pinned_reply_id=355 WHERE id=19;
UPDATE posts SET pinned_reply_id=371 WHERE id=25;
UPDATE posts SET pinned_reply_id=389 WHERE id=35;
UPDATE posts SET pinned_reply_id=413 WHERE id=54;

INSERT INTO post_interactions(user_id,target_type,target_id,type,created_at)
SELECT u.id,'POST',p.id,kind.action,
       TIMESTAMPADD(SECOND, TIMESTAMPDIFF(SECOND,p.created_at,@seed_time)*MOD(u.id*17+p.id,97) DIV 100,p.created_at)
FROM posts p CROSS JOIN users u CROSS JOIN (SELECT 'LIKE' action UNION ALL SELECT 'MARK') kind
WHERE p.status='PUBLISHED' AND u.id>1 AND u.id<>p.author_id
  AND MOD(CRC32(CONCAT(p.id,kind.action,u.id)),100) <
      CASE WHEN p.id=199 THEN IF(kind.action='LIKE' AND u.id=34,100,0)
           WHEN p.id=200 THEN IF(kind.action='LIKE' AND u.id IN (7,11,42),100,0)
           WHEN kind.action='MARK' THEN IF(p.id IN (1,6,18,19,35,45,95,112,136,163,166),18,MOD(p.id,4))
           WHEN p.id IN (17,51,90,112,115,123,128,163) THEN 26
           WHEN p.created_at>@seed_time - INTERVAL 2 HOUR THEN MOD(p.id,7)
           ELSE MOD(p.id*13,12) END;
INSERT INTO post_interactions(user_id,target_type,target_id,type,created_at)
SELECT u.id,'REPLY',r.id,'LIKE',
       TIMESTAMPADD(SECOND, TIMESTAMPDIFF(SECOND,r.created_at,@seed_time)*MOD(u.id*19+r.id,97) DIV 100,r.created_at)
FROM replies r CROSS JOIN users u
WHERE u.id>1 AND u.id<>r.author_id
  AND MOD(CRC32(CONCAT(r.id,'/',u.id)),100)<IF(r.id IN (301,323,146,167,198,478),18,MOD(r.id,5));

UPDATE replies r SET like_count=(
  SELECT COUNT(*) FROM post_interactions i WHERE i.target_type='REPLY' AND i.target_id=r.id AND i.type='LIKE'
);

UPDATE posts SET updated_at=created_at+INTERVAL 30 MINUTE WHERE id IN (153,154);
UPDATE posts SET updated_at=@seed_time - INTERVAL 78 HOUR WHERE id=155;
UPDATE posts SET updated_at=@seed_time - INTERVAL 85 HOUR WHERE id=156;
UPDATE posts p SET
  reply_count=(SELECT COUNT(*) FROM replies r LEFT JOIN replies root ON root.id=r.root_reply_id
               WHERE r.post_id=p.id AND r.status='PUBLISHED'
                 AND (r.root_reply_id IS NULL OR root.status='PUBLISHED')),
  like_count=(SELECT COUNT(*) FROM post_interactions i
              WHERE i.target_type='POST' AND i.target_id=p.id AND i.type='LIKE'),
  mark_count=(SELECT COUNT(*) FROM post_interactions i
              WHERE i.target_type='POST' AND i.target_id=p.id AND i.type='MARK'),
  updated_at=GREATEST(p.updated_at,COALESCE((SELECT MAX(r.created_at) FROM replies r WHERE r.post_id=p.id),p.created_at));

INSERT INTO tasks(id, requester_id, category, matching_mode, title, description, campus, location, delivery_location,
                  deadline, delivery_deadline, reward_type, reward_description, reward_amount, completion_standard, requires_proof,
                  route_hint, provider_id, accepted_at, completed_at, cancelled_at, cancellation_reason, rejection_reason, status, created_at, updated_at) VALUES
  (1,2,'ERRAND','DIRECT_ACCEPT','杜厦一楼有个牛皮纸袋要带到逸夫楼','读书会的展签改完了，一共六张。借块硬纸板垫在底下行吗，我上次自己拿把角给折了','仙林','图书馆一楼服务台','逸夫楼连廊',@seed_time - INTERVAL 137 HOUR,@seed_time - INTERVAL 137 HOUR + INTERVAL 1 DAY,'ONLINE',NULL,20,'连廊有人等，六张齐了给我拍下交接单',1,'走东侧连廊避开楼梯口的人流，纸袋写着“展签二校”。',3,@seed_time - INTERVAL 151 HOUR,@seed_time - INTERVAL 148 HOUR,NULL,NULL,NULL,'COMPLETED',@seed_time - INTERVAL 155 HOUR,@seed_time - INTERVAL 148 HOUR),
  (2,3,'AGENCY','APPLICATION','去活动中心的帮交个借教室的单子','电子社装板子要分两拨，204和206都写在一张单子上了。窗口收完会给回执，麻烦看一眼别漏掉一间','仙林','学生活动中心值班窗',NULL,@seed_time + INTERVAL 12 HOUR,@seed_time + INTERVAL 12 HOUR + INTERVAL 1 DAY,'ONLINE',NULL,18,'拍回执，两个房间分别批没批跟我说下',0,NULL,4,@seed_time - INTERVAL 70 HOUR,NULL,NULL,NULL,NULL,'DISPUTED',@seed_time - INTERVAL 76 HOUR,@seed_time - INTERVAL 63 HOUR),
  (3,12,'AGENCY','APPLICATION','周二包饺子有空来接一下班吗','报名的同学进门自己签到，我得空出手分馅。饭点在门口帮看半小时就行','仙林','学生活动中心',NULL,@seed_time + INTERVAL 10 HOUR,@seed_time + INTERVAL 16 HOUR,'FREE',NULL,NULL,'人到齐把名单交给我',0,'从侧门进，找穿绿马甲的同学拿名单',NULL,NULL,NULL,NULL,NULL,NULL,'PENDING_REVIEW',@seed_time - INTERVAL 22 HOUR,@seed_time - INTERVAL 22 HOUR),
  (4,5,'ERRAND','APPLICATION','南门取两包节目单 有点赶','我们马上要联排了，印店说还得等一刻钟。有没有刚好往小剧场走的帮拿下，四十份已付','仙林','南门文印店','黑匣子剧场侧门',@seed_time - INTERVAL 112 HOUR,@seed_time - INTERVAL 112 HOUR + INTERVAL 1 DAY,'ONLINE',NULL,26,'侧门拿蓝夹子的场务收到两包就行',0,NULL,6,@seed_time - INTERVAL 126 HOUR,NULL,@seed_time - INTERVAL 103 HOUR,'BREACH_REFUND',NULL,'CANCELLED',@seed_time - INTERVAL 130 HOUR,@seed_time - INTERVAL 103 HOUR),
  (6,6,'AGENCY','DIRECT_ACCEPT','北边快递棚子晚上几点收啊','今晚九点才下课，谁在取大件帮瞄一眼门上贴的营业时间，谢了','仙林','北区快递站',NULL,@seed_time - INTERVAL 44 HOUR,@seed_time - INTERVAL 44 HOUR + INTERVAL 1 DAY,'FREE',NULL,NULL,'回个关门时间',0,NULL,NULL,NULL,NULL,@seed_time - INTERVAL 50 HOUR,'REQUESTER_CANCELLED',NULL,'CANCELLED',@seed_time - INTERVAL 62 HOUR,@seed_time - INTERVAL 50 HOUR),
  (7,11,'AGENCY','APPLICATION','有偿蹲个讲座签到','同组俩人临时有实验，报名了去不了。能帮写一下名字么','鼓楼','鼓楼报告厅入口',NULL,@seed_time - INTERVAL 80 HOUR,@seed_time - INTERVAL 80 HOUR + INTERVAL 1 DAY,'ONLINE',NULL,12,'帮缺席的两个人签上',0,NULL,NULL,NULL,NULL,NULL,NULL,'讲座需本人现场登记，不能替缺席成员签到。','REJECTED',@seed_time - INTERVAL 98 HOUR,@seed_time - INTERVAL 95 HOUR),
  (8,2,'TUTORING','APPLICATION','开卷资料排版求救','笔记是平板手写的，六页缩到一张A4正反面，打印出来公式糊了。电脑我带，想请熟悉PDF排版的来图书馆一起调一下，试印我付','仙林','图书馆一楼讨论区',NULL,@seed_time + INTERVAL 42 HOUR,@seed_time + INTERVAL 42 HOUR + INTERVAL 1 DAY,'ONLINE',NULL,24,'帮我排好正反面，试印一张能看清公式',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 16 HOUR,@seed_time - INTERVAL 16 HOUR),
  (9,3,'TUTORING','DIRECT_ACCEPT','Win 合盖外接显示器就没信号','拔掉扩展坞再插偶尔能亮，室友用这块屏没事。求一起排查，线和电脑我都带来','仙林','计算机楼开放工位',NULL,@seed_time + INTERVAL 5 DAY,@seed_time + INTERVAL 5 DAY + INTERVAL 1 DAY,'ONLINE',NULL,15,'能合盖用外屏，解决不了也告诉我卡在哪一步',0,NULL,17,@seed_time - INTERVAL 4 HOUR,NULL,NULL,NULL,NULL,'IN_PROGRESS',@seed_time - INTERVAL 46 HOUR,@seed_time - INTERVAL 4 HOUR),
  (10,2,'ERRAND','DIRECT_ACCEPT','有人从文院回杜厦吗，帮带三本书','室友在资料室等着，三本贴绿便签的散文集。我得在一楼排队打印，下楼就能接','仙林','文学院资料室','杜厦一楼',@seed_time + INTERVAL 60 HOUR,@seed_time + INTERVAL 60 HOUR + INTERVAL 1 DAY,'ONLINE',NULL,10,'三本交到我手里',0,NULL,3,@seed_time - INTERVAL 7 HOUR,NULL,NULL,NULL,NULL,'PENDING_CONFIRMATION',@seed_time - INTERVAL 42 HOUR,@seed_time - INTERVAL 2 HOUR),
  (11,21,'ERRAND','DIRECT_ACCEPT','鼓楼求搬模型，长度快一米','评图要换教室，模型又宽又挡脸，我一个人抬下楼怕撞门。找个人一起托住另一头','鼓楼','建筑馆模型室','建筑馆展厅',@seed_time + INTERVAL 18 HOUR,@seed_time + INTERVAL 21 HOUR,'OFFLINE','请喝热可可',NULL,'屋顶别掉就好，送到展厅',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1367 MINUTE,@seed_time - INTERVAL 1367 MINUTE),
  (12,8,'TUTORING','APPLICATION','口译期末捞个搭档陪练','我翻译你问路，最好说到一半换目的地，我们一到这步就卡。练十五分钟，之后可以互换','仙林','外语楼共享桌',NULL,@seed_time + INTERVAL 37 HOUR,@seed_time + INTERVAL 53 HOUR,'FREE',NULL,NULL,'帮我听下哪句地名漏了',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1714 MINUTE,@seed_time - INTERVAL 1714 MINUTE),
  (13,22,'AGENCY','APPLICATION','小车答辩前求借一根能传数据的安卓老线','手上两根只充电，串口死活不出来。Micro USB，电子楼用十分钟，当面还','仙林','电子楼开放实验室',NULL,@seed_time + INTERVAL 56 HOUR,@seed_time + INTERVAL 72 HOUR,'ONLINE',NULL,16,'电脑能识别就行，插上拍一下设备列表',1,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 9 HOUR,@seed_time - INTERVAL 9 HOUR),
  (14,18,'TUTORING','APPLICATION','有偿招一个试访，十分钟，聊食堂','想问鼓楼同学排队买饭一般等多久。室友说我每道题都在暗示她选很久，找没看过提纲的来试一下','鼓楼','社会学院楼下长桌',NULL,@seed_time + INTERVAL 25 HOUR,@seed_time + INTERVAL 41 HOUR,'ONLINE',NULL,12,'聊完把听着别扭的那两句标出来',1,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 2408 MINUTE,@seed_time - INTERVAL 2408 MINUTE),
  (15,19,'ERRAND','DIRECT_ACCEPT','快递站回三组团带包猫粮','两公斤，取完柜子跟我说声。可以拿我小推车去，一起拿自己大件也行','仙林','仙林快递站','三组团',@seed_time + INTERVAL 44 HOUR,@seed_time + INTERVAL 47 HOUR,'FREE',NULL,NULL,'三组团楼下碰头',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 56 MINUTE,@seed_time - INTERVAL 56 MINUTE),
  (16,4,'AGENCY','APPLICATION','面试的案例题想找个人轮流当面试官','寒假实习二面要读材料当场讲，自己对镜子练老偷看稿。你要也在准备就一人十五分钟吧','鼓楼','南园自习室',NULL,@seed_time + INTERVAL 13 HOUR,@seed_time + INTERVAL 29 HOUR,'OFFLINE','我带两杯热豆浆',NULL,'互相问两轮，帮我记下卡住的地方',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 222 MINUTE,@seed_time - INTERVAL 222 MINUTE),
  (18,5,'AGENCY','APPLICATION','蹲一个拿过相机的拍谢幕','我在台上没法拍，自己的单反和卡给你。最后鞠躬跟大合影各拍几张，前面可以坐着看','仙林','黑匣子剧场',NULL,@seed_time + INTERVAL 34 HOUR,@seed_time + INTERVAL 50 HOUR,'ONLINE',NULL,22,'全员入镜留两张清楚的',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1246 MINUTE,@seed_time - INTERVAL 1246 MINUTE),
  (19,13,'ERRAND','DIRECT_ACCEPT','有经过工程楼的吗，帮还三把内六角','借来装椅子的，工具卷我给你扣在车把上。进门右转有个公共柜','仙林','四组团车棚','工程楼',@seed_time + INTERVAL 20 HOUR,@seed_time + INTERVAL 23 HOUR,'ONLINE',NULL,9,'交给看柜子的同学',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1593 MINUTE,@seed_time - INTERVAL 1593 MINUTE),
  (20,24,'AGENCY','APPLICATION','英语面试想找人互练','交换项目，全英文，每人轮流当面试官问十分钟。周末下午鼓楼见面，想练下被追问，不用准备稿子','鼓楼','南园',NULL,@seed_time + INTERVAL 39 HOUR,@seed_time + INTERVAL 55 HOUR,'FREE',NULL,NULL,'各练一轮，互相提建议',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1940 MINUTE,@seed_time - INTERVAL 1940 MINUTE),
  (21,10,'ERRAND','DIRECT_ACCEPT','文院去打印店顺手带本书','书脊裂了店里说能重新胶装，我跟老板约好了，带去放那就行不用等','仙林','文学院','南门图文店',@seed_time + INTERVAL 58 HOUR,@seed_time + INTERVAL 61 HOUR,'OFFLINE','顺带帮你付十页以内黑白打印',NULL,'书留在柜台报尾号',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 2287 MINUTE,@seed_time - INTERVAL 2287 MINUTE),
  (22,9,'TUTORING','APPLICATION','自行车链子总往外掉 求教怎么调','这周已经弄脏两条裤子了。变速一上最大盘就掉，借了工具，不知道该拧哪颗','仙林','东门车棚',NULL,@seed_time + INTERVAL 27 HOUR,@seed_time + INTERVAL 43 HOUR,'ONLINE',NULL,14,'教我调到换挡不再掉链',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 2634 MINUTE,@seed_time - INTERVAL 2634 MINUTE),
  (24,26,'ERRAND','APPLICATION','有车筐的帮带下考研书','说好送给学妹了，数学加政治快十斤。她在六组团不太方便来拿','仙林','三组团','六组团',@seed_time + INTERVAL 15 HOUR,@seed_time + INTERVAL 18 HOUR,'ONLINE',NULL,11,'一袋书给她就行',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 135 MINUTE,@seed_time - INTERVAL 135 MINUTE),
  (26,17,'AGENCY','DIRECT_ACCEPT','求剪一个实验室开放日的演示视频','两路相机录的，想拼成左右分屏再加字幕。一共四分多钟，字幕文本我写好了。会PR就行，能来的带电脑到计科楼一起剪','仙林','计科楼',NULL,@seed_time + INTERVAL 53 HOUR,@seed_time + INTERVAL 69 HOUR,'ONLINE',NULL,19,'导出一份画面同步、有字幕的mp4',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 94 MINUTE,@seed_time - INTERVAL 94 MINUTE),
  (28,23,'ERRAND','DIRECT_ACCEPT','教院到仙I带一下我的电脑充电器','白色两脚的，忘在研讨室了，室友已经帮收好。我要连上三节课，电量剩百分之十二','仙林','教育学院','仙I门口',@seed_time + INTERVAL 7 HOUR,@seed_time + INTERVAL 10 HOUR,'ONLINE',NULL,8,'交到我这排就行',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 39 MINUTE,@seed_time - INTERVAL 39 MINUTE),
  (29,14,'AGENCY','APPLICATION','想给师姐拍答辩完的捧花照','我们两个人都想入镜，借个手帮按几张，人和北大楼都拍进去就行。我带相机','鼓楼','北大楼前',NULL,@seed_time + INTERVAL 10 HOUR,@seed_time + INTERVAL 26 HOUR,'ONLINE',NULL,13,'拍个合照再拍张竖的',1,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 2513 MINUTE,@seed_time - INTERVAL 2513 MINUTE),
  (30,16,'ERRAND','DIRECT_ACCEPT','化学楼还护目镜，顺路的接','上周借同组的，洗过装袋了。她下午在准备室，谁去上实验能带过去吗','仙林','二组团','化学楼',@seed_time + INTERVAL 29 HOUR,@seed_time + INTERVAL 32 HOUR,'FREE',NULL,NULL,'当面还给她',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 310 MINUTE,@seed_time - INTERVAL 310 MINUTE),
  (31,25,'TUTORING','APPLICATION','双子座那晚的照片怎么批量筛飞机','八百多张，肉眼看累了。有没有人用过堆栈软件，想照着试几十张。可以教你调色','仙林','天文楼',NULL,@seed_time + INTERVAL 48 HOUR,@seed_time + INTERVAL 64 HOUR,'FREE',NULL,NULL,'能把连续几张里移动的亮线找出来',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 657 MINUTE,@seed_time - INTERVAL 657 MINUTE),
  (32,6,'ERRAND','APPLICATION','闲置区收了张折叠桌，想找个带车的','卖家在四组团，折起来大概六十乘四十，我在物理楼楼下接。手提也行有点沉','仙林','四组团','物理楼',@seed_time + INTERVAL 17 HOUR,@seed_time + INTERVAL 20 HOUR,'ONLINE',NULL,17,'桌腿别磕弯，楼下交给我',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 407 MINUTE,@seed_time - INTERVAL 407 MINUTE),
  (33,8,'AGENCY','APPLICATION','法语角缺一个人扮服务员','练点餐，帮我照菜单报两次今天没有这个菜。会说中文就行，旁边有人翻译','仙林','外语楼',NULL,@seed_time + INTERVAL 36 HOUR,@seed_time + INTERVAL 52 HOUR,'OFFLINE','结束请吃蛋挞',NULL,'跟两组同学各走一轮',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1351 MINUTE,@seed_time - INTERVAL 1351 MINUTE),
  (35,4,'ERRAND','DIRECT_ACCEPT','南园帮带一盒蛋挞到北大楼','已经买好了我室友手上拿着，下课要赶校车来不及走回去。轻点放还热的','鼓楼','南园','北大楼',@seed_time + INTERVAL 24 HOUR,@seed_time + INTERVAL 27 HOUR,'ONLINE',NULL,7,'门口递给我',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 2045 MINUTE,@seed_time - INTERVAL 2045 MINUTE),
  (36,18,'AGENCY','APPLICATION','找个手机小屏的试填毕业问卷','我这边电脑上正常，舍友手机点不到量表最右边一列，想再确认下。测试链接乱选就行','鼓楼','鼓楼图书馆',NULL,@seed_time + INTERVAL 43 HOUR,@seed_time + INTERVAL 59 HOUR,'FREE',NULL,NULL,'告诉我屏幕尺寸和能不能选到最右边',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 2392 MINUTE,@seed_time - INTERVAL 2392 MINUTE),
  (37,21,'TUTORING','APPLICATION','CAD 出图救急，窗框细得像根头发','屏幕上看是正常的，打印预览看不见。我想自己把最后一版打出来，带我过一次打印样式吧','鼓楼','建筑馆',NULL,@seed_time + INTERVAL 12 HOUR,@seed_time + INTERVAL 28 HOUR,'ONLINE',NULL,21,'换张图我能自己调好线宽',1,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 189 MINUTE,@seed_time - INTERVAL 189 MINUTE),
  (38,15,'AGENCY','DIRECT_ACCEPT','线代自习搭子再来一个','周三下午数学楼，手里有去年的回忆版，约好一起做两小时，做完互相对一下。不用提前打印我多带一份','仙林','数学楼',NULL,@seed_time + INTERVAL 36 HOUR,@seed_time + INTERVAL 52 HOUR,'FREE',NULL,NULL,'一起做完一套卷子再对答案',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 18 MINUTE,@seed_time - INTERVAL 18 MINUTE),
  (39,22,'ERRAND','DIRECT_ACCEPT','四食堂帮带两个小电机','同学中午在四食堂吃饭，我没空去取。有没有顺路回电子楼的','仙林','四食堂','电子楼',@seed_time + INTERVAL 50 HOUR,@seed_time + INTERVAL 53 HOUR,'ONLINE',NULL,12,'到楼下喊我',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 73 MINUTE,@seed_time - INTERVAL 73 MINUTE),
  (40,24,'TUTORING','APPLICATION','想练一次英文自我介绍 换中文陪练','寒假准备去交换，口语面试要求一分半。我背稿子刚好两分钟，想听听哪段可以删','鼓楼','南园自习区',NULL,@seed_time + INTERVAL 19 HOUR,@seed_time + INTERVAL 35 HOUR,'FREE',NULL,NULL,'掐个表帮我压到九十秒',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1230 MINUTE,@seed_time - INTERVAL 1230 MINUTE),
  (41,5,'ERRAND','DIRECT_ACCEPT','带一个装西装的袋子去排练厅','借同学的主持人衣服，裁缝店刚改好。拿着衣架上面那个钩子走，裤子容易滑','仙林','南门裁缝店','排练厅侧门',@seed_time + INTERVAL 38 HOUR,@seed_time + INTERVAL 41 HOUR,'OFFLINE','请一杯热奶茶',NULL,'衣服裤子都给侧门主持人',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1577 MINUTE,@seed_time - INTERVAL 1577 MINUTE),
  (42,13,'TUTORING','DIRECT_ACCEPT','键盘热插拔底座松了 有人会焊吗','有块旧板能练，想学一下怎么固定，之前一插轴就给顶下去了','仙林','电子楼',NULL,@seed_time + INTERVAL 57 HOUR,@seed_time + INTERVAL 73 HOUR,'ONLINE',NULL,10,'我能自己在废板上焊回去一个底座',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1924 MINUTE,@seed_time - INTERVAL 1924 MINUTE),
  (43,7,'ERRAND','DIRECT_ACCEPT','鼓楼回南园的帮带一件白大褂','早上忘拿，已经洗净装袋了。经过教学楼北门的话我让朋友拿下来','鼓楼','教学楼北门','南园',@seed_time + INTERVAL 26 HOUR,@seed_time + INTERVAL 29 HOUR,'FREE',NULL,NULL,'南园门口碰面交给我',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 2271 MINUTE,@seed_time - INTERVAL 2271 MINUTE),
  (44,26,'AGENCY','APPLICATION','考研书一大箱想借个行李秤','想走快递寄回家，网点让我先估个重量。我抬箱子，你帮我看一眼表就行','仙林','三组团',NULL,@seed_time + INTERVAL 45 HOUR,@seed_time + INTERVAL 61 HOUR,'ONLINE',NULL,9,'称个大概，报个公斤数',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 381 MINUTE,@seed_time - INTERVAL 381 MINUTE),
  (45,20,'ERRAND','DIRECT_ACCEPT','杜厦还书两本，快到期了','晚上在排练，借的两本哲学史今天得还。机器上有一本可能得多扫一次','仙林','小剧场','杜厦自助还书机',@seed_time + INTERVAL 14 HOUR,@seed_time + INTERVAL 17 HOUR,'ONLINE',NULL,6,'看见两本还书成功再走',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 415 MINUTE,@seed_time - INTERVAL 415 MINUTE),
  (46,17,'TUTORING','APPLICATION','训练一断就要重跑 怎么从上次接着训','会存模型了，加载回来学习率又变回最开始的，求会 PyTorch 的同学看一眼我写的保存部分','仙林','计科楼',NULL,@seed_time + INTERVAL 40 HOUR,@seed_time + INTERVAL 56 HOUR,'ONLINE',NULL,16,'中断再启动，步数和学习率能接上',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 155 MINUTE,@seed_time - INTERVAL 155 MINUTE),
  (47,9,'AGENCY','DIRECT_ACCEPT','求带个延长线到测绘课展示教室试试','我们组做了校园地图，想投屏走一遍路线。讲台接口刚好在另一头，有人能借两米的 HDMI 线试五分钟吗','仙林','地理楼一楼',NULL,@seed_time + INTERVAL 52 HOUR,@seed_time + INTERVAL 68 HOUR,'FREE',NULL,NULL,'试完就还，看看能不能把地图投出来',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1109 MINUTE,@seed_time - INTERVAL 1109 MINUTE),
  (48,23,'TUTORING','APPLICATION','教资试讲互练，有人吗','小学数学，抽了个分数的初步认识。希望你中途突然问我一道题，我再陪你练一轮','仙林','教育学院',NULL,@seed_time + INTERVAL 21 HOUR,@seed_time + INTERVAL 37 HOUR,'FREE',NULL,NULL,'各讲十分钟，互相提问',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 82 MINUTE,@seed_time - INTERVAL 82 MINUTE),
  (49,10,'AGENCY','APPLICATION','借个扫描仪扫书里两页插图','手机拍得中间那条缝太黑了。带书去找你，能扫到装订线附近最好','仙林','文学院',NULL,@seed_time + INTERVAL 22 HOUR,@seed_time + INTERVAL 38 HOUR,'ONLINE',NULL,8,'两张图边上的字都清楚',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1803 MINUTE,@seed_time - INTERVAL 1803 MINUTE),
  (50,14,'ERRAND','DIRECT_ACCEPT','鼓楼往南园捎把伞','朋友把透明长柄伞落在我这了，她晚上要赶车。从北大楼走的同学帮个忙','鼓楼','北大楼','南园',@seed_time + INTERVAL 9 HOUR,@seed_time + INTERVAL 12 HOUR,'FREE',NULL,NULL,'南园门口给她就好',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 2150 MINUTE,@seed_time - INTERVAL 2150 MINUTE);

INSERT INTO tasks(id,requester_id,category,matching_mode,title,description,campus,location,delivery_location,deadline,delivery_deadline,reward_type,reward_amount,reward_description,completion_standard,requires_proof,status,created_at,updated_at) VALUES
  (51,31,'ERRAND','DIRECT_ACCEPT','排练室到小剧场捎俩谱架','改地方排了，两只折叠的已经塞进一个袋子了。走后门近，到了喊我','浦口','艺术楼琴房','小剧场侧门',@seed_time + INTERVAL 8 HOUR,@seed_time + INTERVAL 32 HOUR,'ONLINE',12,NULL,'侧门给我就行',0,'OPEN',@seed_time - INTERVAL 178 MINUTE,@seed_time - INTERVAL 178 MINUTE),
  (52,32,'TUTORING','APPLICATION','苏州找个一起复习 Python 上机的','想把前面几次实验从头敲一遍，碰到报错一起看。这周找个下午两点到五点，公教那边有人一起吗','苏州','公共教学楼讨论区',NULL,@seed_time + INTERVAL 35 HOUR,@seed_time + INTERVAL 59 HOUR,'FREE',NULL,NULL,'一起过完文件读写和画图两次实验',0,'OPEN',@seed_time - INTERVAL 47 MINUTE,@seed_time - INTERVAL 47 MINUTE),
  (53,6,'AGENCY','DIRECT_ACCEPT','陪我打会左手球，半小时','羽毛球考试抽的搭档左撇子，想先适应下接发，球我带','仙林','体育馆门口',NULL,@seed_time + INTERVAL 4 HOUR,@seed_time + INTERVAL 28 HOUR,'OFFLINE',NULL,'饮料我带，你挑口味。','接发各练几轮就行',0,'OPEN',@seed_time - INTERVAL 101 MINUTE,@seed_time - INTERVAL 101 MINUTE),
  (54,5,'AGENCY','APPLICATION','篮球年终推送缺几张竖图','期末最后一场，想拍点投篮瞬间，编辑说横版的放不下。求个有长焦的','仙林','篮球场',NULL,@seed_time + INTERVAL 52 HOUR,@seed_time + INTERVAL 76 HOUR,'ONLINE',28,NULL,'挑三张，最好上面能压一行标题',1,'OPEN',@seed_time - INTERVAL 136 MINUTE,@seed_time - INTERVAL 136 MINUTE),
  (55,34,'ERRAND','DIRECT_ACCEPT','做显示器底座的脚垫到了，求带','快递站两个小信封，我在打磨走不开。放包里就行不怕压','苏州','快递站东侧','创客空间一楼',@seed_time + INTERVAL 19 HOUR,@seed_time + INTERVAL 43 HOUR,'ONLINE',6,NULL,'创客空间楼下给我',0,'OPEN',@seed_time - INTERVAL 203 MINUTE,@seed_time - INTERVAL 203 MINUTE),
  (56,10,'TUTORING','APPLICATION','想学手机拍书，怎么拍都是黄的','卖书被问是不是受潮，实际纸还是白的。能借我十分钟看看白平衡怎么调吗','仙林','图书馆西连廊',NULL,@seed_time + INTERVAL 44 HOUR,@seed_time + INTERVAL 68 HOUR,'ONLINE',16,NULL,'我能把那两本书重拍清楚',0,'OPEN',@seed_time - INTERVAL 252 MINUTE,@seed_time - INTERVAL 252 MINUTE),
  (57,4,'ERRAND','DIRECT_ACCEPT','文印店取一份期末论文','两份装订在一起的那袋是我的，一份给老师一份我留着，已经结过账','鼓楼','南门文印店','东楼门厅',@seed_time + INTERVAL 12 HOUR,@seed_time + INTERVAL 36 HOUR,'ONLINE',7,NULL,'东楼门口给我两本',0,'OPEN',@seed_time - INTERVAL 297 MINUTE,@seed_time - INTERVAL 297 MINUTE),
  (58,33,'AGENCY','APPLICATION','食堂拌面试吃，借双手上镜','想拍筷子把拌面挑起来的画面。我得自己举手机。只拍手，面请你吃','浦口','学生食堂二楼',NULL,@seed_time + INTERVAL 68 HOUR,@seed_time + INTERVAL 92 HOUR,'OFFLINE',NULL,'拌面我请','拍到一段拌匀夹起来的就行',0,'OPEN',@seed_time - INTERVAL 342 MINUTE,@seed_time - INTERVAL 342 MINUTE),
  (60,7,'ERRAND','DIRECT_ACCEPT','校车下来捎件实验服','同学从仙林带过来的，我要在北门上课来不及去站台，纸袋带蓝色贴纸','鼓楼','校车停靠点','教学楼北门',@seed_time + INTERVAL 7 HOUR,@seed_time + INTERVAL 31 HOUR,'ONLINE',8,NULL,'衣服和笔记一起给我',0,'OPEN',@seed_time - INTERVAL 429 MINUTE,@seed_time - INTERVAL 429 MINUTE),
  (61,15,'TUTORING','APPLICATION','会网球发球的捞一下','每次球一抛我就往前栽，期末还得靠这个拿分。带一筐球来，互相喂也行','仙林','网球场外侧',NULL,@seed_time + INTERVAL 81 HOUR,@seed_time + INTERVAL 105 HOUR,'ONLINE',24,NULL,'帮我看下抛球往哪边偏',0,'OPEN',@seed_time - INTERVAL 480 MINUTE,@seed_time - INTERVAL 480 MINUTE),
  (62,21,'AGENCY','APPLICATION','建筑模型拍照缺个帮忙举反光板的','明天就要评图了，模型上几棵树把门挡得严严实实。我有白卡，来帮照亮一下入口，二十分钟','鼓楼','建筑馆模型室',NULL,@seed_time + INTERVAL 31 HOUR,@seed_time + INTERVAL 55 HOUR,'ONLINE',32,NULL,'跟我一起拍完正面侧面和俯拍',1,'OPEN',@seed_time - INTERVAL 606 MINUTE,@seed_time - INTERVAL 606 MINUTE),
  (63,12,'AGENCY','DIRECT_ACCEPT','谁在杜厦有长尾夹 分我两个','装订厚度超了，订书机根本按不动。可以拿我刚买的便利贴换','仙林','杜厦打印区',NULL,@seed_time + INTERVAL 109 HOUR,@seed_time + INTERVAL 133 HOUR,'FREE',NULL,NULL,'大号两个就够',0,'OPEN',@seed_time - INTERVAL 699 MINUTE,@seed_time - INTERVAL 699 MINUTE),
  (64,31,'TUTORING','APPLICATION','录进去的贝斯只有左耳有声','耳机换过了，怀疑声卡输入那里选错了。今晚有人能带我试一下吗，东西都带齐','浦口','艺术楼听音室',NULL,@seed_time + INTERVAL 96 HOUR,@seed_time + INTERVAL 120 HOUR,'ONLINE',26,NULL,'再录一小段两边耳机都能听到',0,'OPEN',@seed_time - INTERVAL 819 MINUTE,@seed_time - INTERVAL 819 MINUTE),
  (65,9,'ERRAND','DIRECT_ACCEPT','东门救急 借个打气筒','胎瘪得厉害，车协柜子里那根长的应该还在，经过的人帮带一下，打完我去还','仙林','车协工具柜','东门停车棚',@seed_time + INTERVAL 9 HOUR,@seed_time + INTERVAL 12 HOUR,'OFFLINE',NULL,'给你带瓶热牛奶','东门车棚给我',0,'OPEN',@seed_time - INTERVAL 104 MINUTE,@seed_time - INTERVAL 104 MINUTE),
  (66,26,'AGENCY','APPLICATION','八百米补测想找人帮掐表','四个女生一起，分两组跑，想知道第一圈到底跑多快，手机也行','仙林','田径场终点线',NULL,@seed_time + INTERVAL 64 HOUR,@seed_time + INTERVAL 88 HOUR,'ONLINE',13,NULL,'每人记下第一圈和最后总时间',0,'OPEN',@seed_time - INTERVAL 1000 MINUTE,@seed_time - INTERVAL 1000 MINUTE),
  (67,24,'ERRAND','DIRECT_ACCEPT','鼓楼帮取花，赶答辩合照','订的三枝洋桔梗白纸包的，店员知道。北大楼台阶那里等你，别拎倒了','鼓楼','汉口路花店','北大楼',@seed_time + INTERVAL 28 HOUR,@seed_time + INTERVAL 52 HOUR,'ONLINE',9,NULL,'合影前拿到花',0,'OPEN',@seed_time - INTERVAL 1172 MINUTE,@seed_time - INTERVAL 1172 MINUTE),
  (68,32,'AGENCY','APPLICATION','求个六分半稳定的带跑三公里','西区操场，我一个人第一公里就跑到五分多，后面只想走。这两天早上行吗','苏州','操场西看台',NULL,@seed_time + INTERVAL 140 HOUR,@seed_time + INTERVAL 164 HOUR,'ONLINE',16,NULL,'带我匀速跑完就好',0,'OPEN',@seed_time - INTERVAL 1376 MINUTE,@seed_time - INTERVAL 1376 MINUTE),
  (70,16,'ERRAND','APPLICATION','有车的来，捎两捆实验本','两个班的，十六本。扎好了，有点重。我在化学楼门口接你','仙林','教材科门口','化学楼大厅',@seed_time + INTERVAL 73 HOUR,@seed_time + INTERVAL 97 HOUR,'ONLINE',11,NULL,'两捆本子给我',0,'OPEN',@seed_time - INTERVAL 1563 MINUTE,@seed_time - INTERVAL 1563 MINUTE),
  (71,18,'AGENCY','APPLICATION','访谈前能陪我在社区读几句话吗','那边上午合唱，窗边又临街。想录两段试试坐哪个位置好，试听完就删','鼓楼','社区活动室门口',NULL,@seed_time + INTERVAL 126 HOUR,@seed_time + INTERVAL 150 HOUR,'ONLINE',30,NULL,'挑个能听清声音的座位',0,'OPEN',@seed_time - INTERVAL 1643 MINUTE,@seed_time - INTERVAL 1643 MINUTE),
  (72,33,'ERRAND','DIRECT_ACCEPT','快递站取一箱布丁杯','给排练的同学做甜品，六个空玻璃瓶，有隔板。我去食堂门口接','浦口','快递站','食堂南门',@seed_time + INTERVAL 77 HOUR,@seed_time + INTERVAL 101 HOUR,'ONLINE',10,NULL,'到了一起开箱看看碎没',0,'OPEN',@seed_time - INTERVAL 1782 MINUTE,@seed_time - INTERVAL 1782 MINUTE),
  (74,11,'AGENCY','APPLICATION','借个会拍慢动作的手机录点球','想看看我助跑最后一步哪儿不对，六个球就够，带支架了','鼓楼','运动场器材室',NULL,@seed_time + INTERVAL 63 HOUR,@seed_time + INTERVAL 87 HOUR,'ONLINE',18,NULL,'从侧面拍清楚落脚和触球',0,'OPEN',@seed_time - INTERVAL 1964 MINUTE,@seed_time - INTERVAL 1964 MINUTE),
  (75,19,'AGENCY','APPLICATION','周末羊山湖捞个搭子帮记鸟单','我举着望远镜没手写，说一个你记一个。不需要会认鸟，来了可以轮换','仙林','湖边木栈道入口',NULL,@seed_time + INTERVAL 99 HOUR,@seed_time + INTERVAL 123 HOUR,'FREE',NULL,NULL,'把看到的种类和数量记下来',0,'OPEN',@seed_time - INTERVAL 2093 MINUTE,@seed_time - INTERVAL 2093 MINUTE),
  (76,25,'ERRAND','DIRECT_ACCEPT','仙林快印店拿星空明信片打样','第一次印全黑，重印了三张。麻烦拿白色信封那份，别跟人家的证件照搞混了','仙林','西门图文店','天文楼',@seed_time + INTERVAL 154 HOUR,@seed_time + INTERVAL 178 HOUR,'ONLINE',9,NULL,'三张都到就行',0,'OPEN',@seed_time - INTERVAL 2359 MINUTE,@seed_time - INTERVAL 2359 MINUTE);

INSERT INTO tasks(id,requester_id,category,matching_mode,title,description,campus,location,delivery_location,deadline,delivery_deadline,reward_type,reward_amount,reward_description,completion_standard,requires_proof,status,created_at,updated_at) VALUES
  (101,16,'ERRAND','DIRECT_ACCEPT','四组团捎个快递，纸箱别扔','一双鞋，不沉。可能要退货，所以箱子也一起给我带回来，别在驿站拆了🙏','仙林','快递站','四组团门口',@seed_time + INTERVAL 12 HOUR,@seed_time + INTERVAL 14 HOUR,'ONLINE',4,NULL,'鞋盒和外箱一起交给我',0,'OPEN',@seed_time - INTERVAL 95 MINUTE,@seed_time - INTERVAL 95 MINUTE),
  (102,17,'AGENCY','APPLICATION','仙林找人帮搬宿舍，缺一位','四组团换楼，一张折叠桌和两个收纳箱。两边都在二楼，没电梯。我有平板车，主要是桌子上下楼要两个人抬。明晚七点左右，半小时能弄完','仙林','四组团楼下',NULL,@seed_time + INTERVAL 36 HOUR,@seed_time + INTERVAL 60 HOUR,'ONLINE',25,NULL,'帮我把桌子和两个箱子搬到新宿舍门口',0,'OPEN',@seed_time - INTERVAL 24 MINUTE,@seed_time - INTERVAL 24 MINUTE),
  (103,4,'ERRAND','DIRECT_ACCEPT','南园有小推车的来一下','出个24寸显示器，没原箱，想请人带车和我一起搬到南园门口。下楼我自己来。','鼓楼','南园宿舍区','南园门口',@seed_time + INTERVAL 14 HOUR,@seed_time + INTERVAL 17 HOUR,'ONLINE',8,NULL,'屏幕立着放，送到门口交给买家',0,'OPEN',@seed_time - INTERVAL 44 MINUTE,@seed_time - INTERVAL 44 MINUTE),
  (104,31,'AGENCY','APPLICATION','求扒一小段贝斯谱','跨年排练版前奏和网上的谱对不上，差不多十五秒，能帮我听一下根音吗？','浦口','浦口排练室',NULL,@seed_time + INTERVAL 40 HOUR,@seed_time + INTERVAL 72 HOUR,'OFFLINE',NULL,'请喝热奶茶','把前四小节的音名写给我，跟原曲合一遍',0,'OPEN',@seed_time - INTERVAL 58 MINUTE,@seed_time - INTERVAL 58 MINUTE),
  (105,32,'ERRAND','DIRECT_ACCEPT','有从食堂回宿舍的吗','围巾忘凳子上了，问过阿姨说在一楼收银那，灰的带流苏。顺路的同学帮我带下','苏州','一楼收银台','宿舍区快递柜旁',@seed_time + INTERVAL 9 HOUR,@seed_time + INTERVAL 10 HOUR,'ONLINE',3,NULL,'围巾拿到就行',0,'OPEN',@seed_time - INTERVAL 78 MINUTE,@seed_time - INTERVAL 78 MINUTE),
  (106,18,'TUTORING','APPLICATION','用研实习一面，求模拟','20分钟左右，我有个访谈项目总是被追问样本怎么选的。最好是面过用研的朋友，能问尖锐点','鼓楼','鼓楼北大楼附近',NULL,@seed_time + INTERVAL 68 HOUR,@seed_time + INTERVAL 80 HOUR,'FREE',NULL,NULL,'模拟一次项目追问，指出我哪句没答到点上',0,'OPEN',@seed_time - INTERVAL 93 MINUTE,@seed_time - INTERVAL 93 MINUTE),
  (107,10,'AGENCY','DIRECT_ACCEPT','借个行李秤称一下20寸箱子','要给同学试箱子，顺便称个净重。家里的体重秤完全没反应，来回十分钟','仙林','四组团',NULL,@seed_time + INTERVAL 14 HOUR,@seed_time + INTERVAL 19 HOUR,'ONLINE',6,NULL,'当面称一次，告诉我空箱几公斤',0,'OPEN',@seed_time - INTERVAL 128 MINUTE,@seed_time - INTERVAL 128 MINUTE),
  (108,34,'TUTORING','APPLICATION','焊盘掉了还能救吗','旧键盘左 shift 不灵，我自己换轴把铜皮带下来了。想找修过的同学教我看走线，有报废板可以练','苏州','创客空间',NULL,@seed_time + INTERVAL 27 HOUR,@seed_time + INTERVAL 55 HOUR,'ONLINE',16,NULL,'能在废板上找到同一路的测试点，通断量给我看',0,'OPEN',@seed_time - INTERVAL 146 MINUTE,@seed_time - INTERVAL 146 MINUTE),
  (109,5,'AGENCY','APPLICATION','借两件黑色学士服拍十分钟','补拍毕业照，有帽子就行，不用领子。身高一个160一个175。拍完当场还','仙林','二源广场',NULL,@seed_time + INTERVAL 32 HOUR,@seed_time + INTERVAL 54 HOUR,'ONLINE',20,NULL,'两件衣服和帽子借到，拍完双方点清',0,'OPEN',@seed_time - INTERVAL 173 MINUTE,@seed_time - INTERVAL 173 MINUTE),
  (110,24,'ERRAND','DIRECT_ACCEPT','帮我拿个团购袋到南园','买了麻薯和牛奶，已经付过了。两瓶奶是玻璃的，车筐装不下就别接啦','鼓楼','汉口路自提点','南园门口',@seed_time + INTERVAL 7 HOUR,@seed_time + INTERVAL 9 HOUR,'OFFLINE',NULL,'分你两颗麻薯','两瓶牛奶一盒麻薯，送到我下来接',0,'OPEN',@seed_time - INTERVAL 225 MINUTE,@seed_time - INTERVAL 225 MINUTE),
  (111,8,'TUTORING','APPLICATION','高数换法语，有人互助吗','想考前一起自习两次，重点补积分和级数。我法语专业，可以帮你对口试、听写，时间再商量','仙林','杜厦讨论区',NULL,@seed_time + INTERVAL 43 HOUR,@seed_time + INTERVAL 67 HOUR,'FREE',NULL,NULL,'一起复习一次，一人半小时',0,'OPEN',@seed_time - INTERVAL 251 MINUTE,@seed_time - INTERVAL 251 MINUTE),
  (112,33,'ERRAND','DIRECT_ACCEPT','打印店取两本胶装的报告','两份都是蓝皮的，已付款。别拿成隔壁那摞白皮的哈','浦口','校门口图文店','浦口食堂门口',@seed_time + INTERVAL 18 HOUR,@seed_time + INTERVAL 21 HOUR,'ONLINE',5,NULL,'蓝皮报告两本交到手',0,'OPEN',@seed_time - INTERVAL 292 MINUTE,@seed_time - INTERVAL 292 MINUTE),
  (114,7,'ERRAND','DIRECT_ACCEPT','下班太晚，能帮我取下改好的裤子吗','灰色牛仔裤改短三厘米，钱已经付了。我下班在门口等你','鼓楼','汉口路裁缝店','鼓楼医院旁地铁口',@seed_time + INTERVAL 15 HOUR,@seed_time + INTERVAL 19 HOUR,'ONLINE',7,NULL,'核对取衣联，带回一条裤子',0,'OPEN',@seed_time - INTERVAL 367 MINUTE,@seed_time - INTERVAL 367 MINUTE),
  (115,22,'TUTORING','APPLICATION','循迹小车过弯就飞，求个懂 PID 的','电机方向刚改好，直线凑合，弯道直接飞出去了。只想学下怎么调参数，板子和代码都带来','仙林','电子楼',NULL,@seed_time + INTERVAL 16 HOUR,@seed_time + INTERVAL 35 HOUR,'ONLINE',12,NULL,'带我调一次，看懂串口里误差正负号',0,'OPEN',@seed_time - INTERVAL 10 MINUTE,@seed_time - INTERVAL 10 MINUTE),
  (116,26,'AGENCY','APPLICATION','急求拍一段跑姿，30秒就够','朋友说我落地声音特别大，想看看自己怎么跑的。手机开慢动作就行，跑两圈','仙林','方肇周体育馆外',NULL,@seed_time + INTERVAL 21 HOUR,@seed_time + INTERVAL 34 HOUR,'ONLINE',15,NULL,'正侧面和后面各一段，能看到脚落地',1,'OPEN',@seed_time - INTERVAL 481 MINUTE,@seed_time - INTERVAL 481 MINUTE),
  (118,23,'TUTORING','APPLICATION','想找上过教育统计的同学带我复习一次上机','期中之后缺了两次实验，SPSS用不熟。想拿教材的数据把导入、分组、t检验和导出表格从头过一遍，大概一小时。线上也行','仙林','仙林教学楼讨论区',NULL,@seed_time + INTERVAL 31 HOUR,@seed_time + INTERVAL 54 HOUR,'ONLINE',15,NULL,'我能自己跑完一份样例，读懂输出的表',0,'OPEN',@seed_time - INTERVAL 689 MINUTE,@seed_time - INTERVAL 689 MINUTE),
  (119,31,'ERRAND','DIRECT_ACCEPT','顺路帮忙带根吉他背带','夹在琴包侧袋里，黑白格子那条。我先去搬箱子了','浦口','琴房值班台','小剧场后门',@seed_time + INTERVAL 48 HOUR,@seed_time + INTERVAL 51 HOUR,'FREE',NULL,NULL,'交给弹贝斯的就行',0,'OPEN',@seed_time - INTERVAL 713 MINUTE,@seed_time - INTERVAL 713 MINUTE),
  (120,32,'AGENCY','DIRECT_ACCEPT','二手手环到手了，求借个充电器试试','小米手环8，插上没反应，想确定是线坏还是手环坏了。带过来试五分钟就好','苏州','苏州操场看台',NULL,@seed_time + INTERVAL 23 HOUR,@seed_time + INTERVAL 30 HOUR,'OFFLINE',NULL,'请喝咖啡','换一根正常的线试充，看是否亮屏',0,'OPEN',@seed_time - INTERVAL 816 MINUTE,@seed_time - INTERVAL 816 MINUTE),
  (121,34,'ERRAND','APPLICATION','有车筐的帮带一下球','一袋三个篮球，步行拿太费劲。不着急，明天训练前到就行','苏州','宿舍区','苏州篮球场',@seed_time + INTERVAL 16 HOUR,@seed_time + INTERVAL 22 HOUR,'ONLINE',10,NULL,'三个球都到，网袋也要',0,'OPEN',@seed_time - INTERVAL 911 MINUTE,@seed_time - INTERVAL 911 MINUTE),
  (122,11,'TUTORING','APPLICATION','英文模拟法庭开场白，想练发音','稿子三分钟，几个词一直绊嘴，想找人听听。申请说一下你方便的时间吧','鼓楼','鼓楼图书馆外',NULL,@seed_time + INTERVAL 72 HOUR,@seed_time + INTERVAL 96 HOUR,'ONLINE',30,NULL,'完整练两次，把听不清的词圈出来',0,'OPEN',@seed_time - INTERVAL 990 MINUTE,@seed_time - INTERVAL 990 MINUTE),
  (123,33,'TUTORING','APPLICATION','求教室内拍视频怎么去频闪','拍琴房那两盏灯画面上全是横条。手机和相机都有，拿哪台试都行','浦口','艺术楼琴房',NULL,@seed_time + INTERVAL 45 HOUR,@seed_time + INTERVAL 60 HOUR,'OFFLINE',NULL,'互拍一套证件照','教我调快门，录一段没有横纹的',0,'OPEN',@seed_time - INTERVAL 1120 MINUTE,@seed_time - INTERVAL 1120 MINUTE),
  (124,12,'AGENCY','APPLICATION','志愿者签到处缺一个人','换书摊开门前半小时，帮来的人找对应的班次，签名让本人签。','仙林','西连廊',NULL,@seed_time + INTERVAL 24 HOUR,@seed_time + INTERVAL 35 HOUR,'ONLINE',10,NULL,'按班次把签到表分好，交给下一班同学',0,'PENDING_REVIEW',@seed_time - INTERVAL 1460 MINUTE,@seed_time - INTERVAL 1460 MINUTE);

INSERT INTO tasks(id,requester_id,category,matching_mode,title,description,campus,location,delivery_location,deadline,delivery_deadline,reward_type,reward_amount,reward_description,completion_standard,requires_proof,status,created_at,updated_at) VALUES
  (130,32,'AGENCY','APPLICATION','想借台 Windows 笔记本试一下答辩','课设演示在我电脑能开，助教电脑上最下面一排按钮点不到。想借一台14寸的现场试下不同缩放比例。不装软件，用Chrome打开就行，十分钟','苏州','西区教学楼',NULL,@seed_time + INTERVAL 18 HOUR,@seed_time + INTERVAL 31 HOUR,'ONLINE',8,NULL,'现场试一下缩放和投屏，拍下出问题的页面',0,'OPEN',@seed_time - INTERVAL 711 MINUTE,@seed_time - INTERVAL 711 MINUTE),
  (131,19,'AGENCY','APPLICATION','院刊周三送印，求帮忙校对两篇稿子','生科这期两篇加起来三千字左右，想找人帮忙过一遍错别字和英文名。今晚发word，明天中午之前回我就行','仙林','生命楼一楼',NULL,@seed_time + INTERVAL 11 HOUR,@seed_time + INTERVAL 15 HOUR,'FREE',NULL,NULL,'在原稿里用修订或批注标出来',0,'OPEN',@seed_time - INTERVAL 527 MINUTE,@seed_time - INTERVAL 527 MINUTE),
  (132,15,'AGENCY','APPLICATION','周三读书会缺个人管投影和线上会议','数学楼，线下讲 Lean，有苏州的同学线上听。需要提前十分钟过来试麦，现场帮忙切下屏幕共享，整场大概一小时','仙林','数学楼讨论室',NULL,@seed_time + INTERVAL 30 HOUR,@seed_time + INTERVAL 39 HOUR,'ONLINE',16,NULL,'提前试投影和麦克风，会议结束把录屏发我',0,'OPEN',@seed_time - INTERVAL 207 MINUTE,@seed_time - INTERVAL 207 MINUTE),
  (133,33,'AGENCY','APPLICATION','求帮忙听写一小段英文','采访作业，有一段杂音太大了怎么也听不出来。半分钟左右，发你音频','浦口','艺术楼剪辑室',NULL,@seed_time + INTERVAL 20 HOUR,@seed_time + INTERVAL 28 HOUR,'ONLINE',8,NULL,'听清的部分打字发我就行',0,'OPEN',@seed_time - INTERVAL 102 MINUTE,@seed_time - INTERVAL 102 MINUTE),
  (134,22,'AGENCY','APPLICATION','电子楼求补焊一根电机线','小车摔了一下，一根线从电机的焊片上掉了。我这边没烙铁，想找有工具的同学帮忙焊回去。中午我带车来找你，十来分钟','仙林','电子楼北门',NULL,@seed_time + INTERVAL 16 HOUR,@seed_time + INTERVAL 24 HOUR,'ONLINE',12,NULL,'一根线焊回去，接上电池试下电机能转',0,'OPEN',@seed_time - INTERVAL 223 MINUTE,@seed_time - INTERVAL 223 MINUTE),
  (135,26,'AGENCY','APPLICATION','找人互改简历','准备投寒假实习，商科方向。有空的交换看看？','仙林','三组团自习室',NULL,@seed_time + INTERVAL 17 HOUR,@seed_time + INTERVAL 26 HOUR,'FREE',NULL,NULL,'互相提点修改意见',0,'OPEN',@seed_time - INTERVAL 254 MINUTE,@seed_time - INTERVAL 254 MINUTE),
  (136,13,'ERRAND','DIRECT_ACCEPT','东门到工程楼带个鼠标垫','跟同学收的，已经付过钱了。中午路过的帮忙带下','仙林','东门车棚','工程楼一楼',@seed_time + INTERVAL 12 HOUR,@seed_time + INTERVAL 14 HOUR,'ONLINE',5,NULL,'送到工程楼一楼',0,'OPEN',@seed_time - INTERVAL 78 MINUTE,@seed_time - INTERVAL 78 MINUTE),
  (137,31,'TUTORING','APPLICATION','求教怎么对拍','贝斯自己录的，跟鼓对到第二段就开始飘。想请会用logic的同学教一下，设备我带','浦口','排练室',NULL,@seed_time + INTERVAL 30 HOUR,@seed_time + INTERVAL 50 HOUR,'ONLINE',18,NULL,'教我把第二段对齐',0,'OPEN',@seed_time - INTERVAL 456 MINUTE,@seed_time - INTERVAL 456 MINUTE),
  (138,7,'ERRAND','DIRECT_ACCEPT','南园带块kt板到图书馆','明天上午pre要用，60×90的，步行比较好拿','鼓楼','南园门口','鼓楼图书馆',@seed_time + INTERVAL 11 HOUR,@seed_time + INTERVAL 15 HOUR,'ONLINE',6,NULL,'送到鼓楼图书馆门口',0,'OPEN',@seed_time - INTERVAL 222 MINUTE,@seed_time - INTERVAL 222 MINUTE),
  (139,34,'AGENCY','APPLICATION','学术人格比赛求安卓机试用','我们做了个拍笔记生成复习卡的小程序，苹果上能正常跑，安卓还没试过。想找人拿张随手写的便签跑一遍，不用传个人资料','苏州','西区教学楼',NULL,@seed_time + INTERVAL 9 HOUR,@seed_time + INTERVAL 15 HOUR,'FREE',NULL,NULL,'用相册选张图，截一下生成的卡片给我',0,'OPEN',@seed_time - INTERVAL 390 MINUTE,@seed_time - INTERVAL 390 MINUTE);

INSERT INTO tasks(id,requester_id,category,matching_mode,title,description,campus,location,delivery_location,deadline,delivery_deadline,reward_type,reward_amount,reward_description,completion_standard,requires_proof,status,created_at,updated_at) VALUES
  (141,13,'AGENCY','APPLICATION','借个懒人支架拍课设','夹手机的那种，得能俯拍。仙林我自己来取，用一下午就还','仙林','工程楼一楼',NULL,@seed_time + INTERVAL 15 HOUR,@seed_time + INTERVAL 22 HOUR,'FREE',NULL,NULL,'能夹在桌沿上，拍完当天还',0,'OPEN',@seed_time - INTERVAL 106 MINUTE,@seed_time - INTERVAL 106 MINUTE),
  (142,31,'AGENCY','APPLICATION','浦口求帮忙翻谱','排练缺个人，六页谱子，能看懂五线谱就行。大概半小时','浦口','浦口琴房',NULL,@seed_time + INTERVAL 40 HOUR,@seed_time + INTERVAL 49 HOUR,'OFFLINE',NULL,'排练结束请你喝杯热巧','跟着排两遍，帮我翻下谱',0,'OPEN',@seed_time - INTERVAL 390 MINUTE,@seed_time - INTERVAL 390 MINUTE),
  (143,5,'AGENCY','APPLICATION','校报约访 做过机器人课设的同学看下','想找两三位同学聊一下这学期的课设，线上语音十几分钟，时间可以商量。发之前会给你看稿','仙林','校报编辑室',NULL,@seed_time + INTERVAL 21 HOUR,@seed_time + INTERVAL 37 HOUR,'FREE',NULL,NULL,'约好时间聊一会就行',0,'OPEN',@seed_time - INTERVAL 569 MINUTE,@seed_time - INTERVAL 569 MINUTE);

INSERT INTO tasks(id,requester_id,provider_id,category,matching_mode,title,description,campus,location,deadline,delivery_deadline,reward_type,reward_amount,reward_description,completion_standard,status,created_at,accepted_at,completed_at,cancelled_at,cancellation_reason,updated_at) VALUES
  (77,2,5,'AGENCY','DIRECT_ACCEPT','翻拍四页老书给我做汇报','四本书都夹了纸条，只拍里面那两行手写的题词，下面署名别放进去','仙林','图书馆',@seed_time - INTERVAL 180 HOUR,@seed_time - INTERVAL 156 HOUR,'ONLINE',20,NULL,'四张原图，投到大屏还能看清','COMPLETED',@seed_time - INTERVAL 192 HOUR,@seed_time - INTERVAL 190 HOUR,@seed_time - INTERVAL 184 HOUR,NULL,NULL,@seed_time - INTERVAL 184 HOUR),
  (78,3,2,'AGENCY','DIRECT_ACCEPT','借台苹果电脑试一下我们组的网站','全组都是Windows，老师平时用Safari。想在答辩前找个人帮点一遍登录和上传','仙林','计科楼',@seed_time - INTERVAL 270 HOUR,@seed_time - INTERVAL 246 HOUR,'FREE',NULL,NULL,'告诉我哪个页面没反应，截个图','COMPLETED',@seed_time - INTERVAL 282 HOUR,@seed_time - INTERVAL 280 HOUR,@seed_time - INTERVAL 274 HOUR,NULL,NULL,@seed_time - INTERVAL 274 HOUR),
  (79,31,33,'AGENCY','DIRECT_ACCEPT','排练录音帮我听听曲序','节目单换过两次，现在我听前奏已经听晕了。帮对下哪两首顺序反了','浦口','艺术楼',@seed_time - INTERVAL 146 HOUR,@seed_time - INTERVAL 122 HOUR,'ONLINE',14,NULL,'对着节目单标一下曲名','COMPLETED',@seed_time - INTERVAL 158 HOUR,@seed_time - INTERVAL 156 HOUR,@seed_time - INTERVAL 150 HOUR,NULL,NULL,@seed_time - INTERVAL 150 HOUR),
  (80,34,32,'AGENCY','DIRECT_ACCEPT','苏州求带游标卡尺来量两个孔','准备打个转接件，不敢拿直尺估。量个孔径跟中心距，十分钟','苏州','创客空间',@seed_time - INTERVAL 200 HOUR,@seed_time - INTERVAL 176 HOUR,'ONLINE',16,NULL,'记下两个数给我','COMPLETED',@seed_time - INTERVAL 212 HOUR,@seed_time - INTERVAL 210 HOUR,@seed_time - INTERVAL 204 HOUR,NULL,NULL,@seed_time - INTERVAL 204 HOUR),
  (81,5,9,'AGENCY','DIRECT_ACCEPT','借辆自行车跟拍最后一圈','想拍朋友冲线，能不能骑慢点帮我从场边跟过去，我站终点拍正面','仙林','田径场外圈',@seed_time - INTERVAL 309 HOUR,@seed_time - INTERVAL 285 HOUR,'ONLINE',18,NULL,'留一段侧面的连续视频','COMPLETED',@seed_time - INTERVAL 321 HOUR,@seed_time - INTERVAL 319 HOUR,@seed_time - INTERVAL 313 HOUR,NULL,NULL,@seed_time - INTERVAL 313 HOUR),
  (82,9,3,'AGENCY','DIRECT_ACCEPT','车灯没电了，借根线试试','找不到原配线，有人手里有老款安卓线吗。先试一下是不是灯坏了','仙林','东门车棚',@seed_time - INTERVAL 448 HOUR,@seed_time - INTERVAL 424 HOUR,'OFFLINE',NULL,'一杯热可可。','插上看看指示灯亮不亮','COMPLETED',@seed_time - INTERVAL 460 HOUR,@seed_time - INTERVAL 458 HOUR,@seed_time - INTERVAL 452 HOUR,NULL,NULL,@seed_time - INTERVAL 452 HOUR),
  (83,4,21,'AGENCY','DIRECT_ACCEPT','英语展示帮我录一遍','想看下我讲的时候是不是老低头，站在教室最后拍就行','鼓楼','鼓楼报告厅',@seed_time - INTERVAL 147 HOUR,@seed_time - INTERVAL 123 HOUR,'ONLINE',15,NULL,'从上台拍到最后一页','COMPLETED',@seed_time - INTERVAL 159 HOUR,@seed_time - INTERVAL 157 HOUR,@seed_time - INTERVAL 151 HOUR,NULL,NULL,@seed_time - INTERVAL 151 HOUR),
  (84,10,2,'AGENCY','DIRECT_ACCEPT','四六级收音机借我试十分钟','刚收了二手的不太放心，找个有正常机器的在同一个地方试音','仙林','四组团',@seed_time - INTERVAL 238 HOUR,@seed_time - INTERVAL 214 HOUR,'ONLINE',12,NULL,'比一下能不能收到同一个台','COMPLETED',@seed_time - INTERVAL 250 HOUR,@seed_time - INTERVAL 248 HOUR,@seed_time - INTERVAL 242 HOUR,NULL,NULL,@seed_time - INTERVAL 242 HOUR),
  (85,22,13,'AGENCY','DIRECT_ACCEPT','有没有拔轴器，帮忙看看空格旁这几颗','借室友的键盘有两个键按下去回不来。怕掰断不敢拔，有人会拆吗','仙林','电子楼',@seed_time - INTERVAL 79 HOUR,@seed_time - INTERVAL 55 HOUR,'ONLINE',19,NULL,'试试这四颗能不能正常回弹','COMPLETED',@seed_time - INTERVAL 91 HOUR,@seed_time - INTERVAL 89 HOUR,@seed_time - INTERVAL 83 HOUR,NULL,NULL,@seed_time - INTERVAL 83 HOUR),
  (86,12,10,'AGENCY','DIRECT_ACCEPT','一起把捐的教材按版次挑一下','给下届同学的书，新旧版封面长一样。翻一下版权页，旧版单放','仙林','西连廊',@seed_time - INTERVAL 62 HOUR,@seed_time - INTERVAL 38 HOUR,'FREE',NULL,NULL,'告诉我新版还剩几本','COMPLETED',@seed_time - INTERVAL 74 HOUR,@seed_time - INTERVAL 72 HOUR,@seed_time - INTERVAL 66 HOUR,NULL,NULL,@seed_time - INTERVAL 66 HOUR),
  (87,33,31,'AGENCY','DIRECT_ACCEPT','浦口帮忙听个食堂采访','剪到一半没感觉了，想找个人标下哪儿停顿特别长','浦口','学生食堂',@seed_time - INTERVAL 241 HOUR,@seed_time - INTERVAL 217 HOUR,'ONLINE',22,NULL,'发几个时间点就行','COMPLETED',@seed_time - INTERVAL 253 HOUR,@seed_time - INTERVAL 251 HOUR,@seed_time - INTERVAL 245 HOUR,NULL,NULL,@seed_time - INTERVAL 245 HOUR),
  (88,32,34,'AGENCY','DIRECT_ACCEPT','想找人帮拍个冲线视频','和同门约了跑完摆个姿势，求在终点帮我拍十几秒竖屏','苏州','西区操场',@seed_time - INTERVAL 522 HOUR,@seed_time - INTERVAL 498 HOUR,'ONLINE',8,NULL,'拍到我们一起过线','COMPLETED',@seed_time - INTERVAL 534 HOUR,@seed_time - INTERVAL 532 HOUR,@seed_time - INTERVAL 526 HOUR,NULL,NULL,@seed_time - INTERVAL 526 HOUR),
  (89,17,3,'TUTORING','DIRECT_ACCEPT','帮我看看电脑为啥刚开机内存就满了','还没开训练就占了快九成了，想学下怎么查哪个进程有问题','仙林','计算机楼',@seed_time - INTERVAL 120 HOUR,@seed_time - INTERVAL 96 HOUR,'ONLINE',25,NULL,'找到最吃内存的程序给我看','COMPLETED',@seed_time - INTERVAL 132 HOUR,@seed_time - INTERVAL 130 HOUR,@seed_time - INTERVAL 124 HOUR,NULL,NULL,@seed_time - INTERVAL 124 HOUR),
  (90,18,4,'AGENCY','DIRECT_ACCEPT','帮我理一下访谈录音的顺序','从录音笔拷出来文件名重了，按开始时间看一下中间有没有跳号','鼓楼','社区活动室',@seed_time - INTERVAL 193 HOUR,@seed_time - INTERVAL 169 HOUR,'ONLINE',10,NULL,'发个按时间排好的编号表','COMPLETED',@seed_time - INTERVAL 205 HOUR,@seed_time - INTERVAL 203 HOUR,@seed_time - INTERVAL 197 HOUR,NULL,NULL,@seed_time - INTERVAL 197 HOUR),
  (91,2,12,'AGENCY','DIRECT_ACCEPT','借充电宝十分钟，手机自动关机了','要扫借书码，苹果老口，充到能开机就行。人就在门口','仙林','杜厦门口',@seed_time - INTERVAL 14 HOUR,@seed_time + INTERVAL 10 HOUR,'ONLINE',10,NULL,'借完书当面还','COMPLETED',@seed_time - INTERVAL 26 HOUR,@seed_time - INTERVAL 24 HOUR,@seed_time - INTERVAL 18 HOUR,NULL,NULL,@seed_time - INTERVAL 18 HOUR),
  (92,2,9,'AGENCY','DIRECT_ACCEPT','帮还一下借的露营车','箱子轮子掉了，刚借来拖东西。现在东西卸完了我还得去打印，找个人把车推回去','仙林','杜厦门口',@seed_time - INTERVAL 6 HOUR,@seed_time + INTERVAL 18 HOUR,'ONLINE',12,NULL,'还给东门租车点，拍下退还凭条','IN_PROGRESS',@seed_time - INTERVAL 18 HOUR,@seed_time - INTERVAL 16 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 3 HOUR),
  (93,5,3,'AGENCY','DIRECT_ACCEPT','救急 借个C口转HDMI','晚会排练教室只有一根HDMI线，电脑没这个口，借一节课就还','仙林','编辑室',@seed_time - INTERVAL 55 HOUR,@seed_time - INTERVAL 31 HOUR,'ONLINE',18,NULL,'接上能投屏','CANCELLED',@seed_time - INTERVAL 67 HOUR,@seed_time - INTERVAL 65 HOUR,NULL,@seed_time - INTERVAL 55 HOUR,'MUTUAL_RELEASE',@seed_time - INTERVAL 55 HOUR),
  (94,3,17,'AGENCY','DIRECT_ACCEPT','课设网页帮测一轮手机适配','我们仨手机屏幕都大，想借台小屏看看下面的提交按钮会不会挡住。报下型号和浏览器','仙林','计科楼',@seed_time - INTERVAL 17 HOUR,@seed_time + INTERVAL 19 HOUR,'ONLINE',16,NULL,'写清型号、浏览器和提交按钮能否点到','IN_PROGRESS',@seed_time - INTERVAL 29 HOUR,@seed_time - INTERVAL 27 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 5 HOUR),
  (95,31,33,'AGENCY','DIRECT_ACCEPT','浦口排练前帮试五个话筒','上次唱到一半没声了，打开挨个说两句，没电的记下几号','浦口','艺术楼',@seed_time - INTERVAL 34 HOUR,@seed_time + INTERVAL 20 HOUR,'ONLINE',12,NULL,'回我哪些能用，哪些该换电池','PENDING_CONFIRMATION',@seed_time - INTERVAL 46 HOUR,@seed_time - INTERVAL 44 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 2 HOUR),
  (96,34,32,'AGENCY','DIRECT_ACCEPT','学术人格比赛求试用，想找个完全没看过原型的','刚赶了一版出来。拿手机按自己习惯点，卡在哪里直接说，别听我解释。大概五分钟','苏州','公共教学楼',@seed_time - INTERVAL 22 HOUR,@seed_time + INTERVAL 34 HOUR,'ONLINE',10,NULL,'告诉我能不能看到结果页，哪一步最容易卡','IN_PROGRESS',@seed_time - INTERVAL 34 HOUR,@seed_time - INTERVAL 32 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 6 HOUR),
  (97,21,4,'AGENCY','DIRECT_ACCEPT','建筑馆求借直尺量一下灰板','店里说有三种厚度，想知道哪种能卡进模型槽里，剩的那片我放门口了','鼓楼','建筑馆',@seed_time - INTERVAL 27 HOUR,@seed_time - INTERVAL 3 HOUR,'ONLINE',12,NULL,'帮我试出能卡住的那种厚度','IN_PROGRESS',@seed_time - INTERVAL 39 HOUR,@seed_time - INTERVAL 37 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 37 HOUR),
  (98,33,NULL,'AGENCY','DIRECT_ACCEPT','浦口蹲个人帮我拍个吃播开头','露脸的部分我自己来，缺个在对面帮忙拿手机的，拍两口就结束','浦口','学生食堂',@seed_time - INTERVAL 59 HOUR,@seed_time - INTERVAL 35 HOUR,'ONLINE',8,NULL,'横屏拍个开头给我','CANCELLED',@seed_time - INTERVAL 71 HOUR,NULL,NULL,@seed_time - INTERVAL 59 HOUR,'RECRUITMENT_TIMEOUT',@seed_time - INTERVAL 59 HOUR),
  (99,12,2,'AGENCY','DIRECT_ACCEPT','包饺子想借厨房秤试下馅够不够','买了两袋馅，想知道每个大概包几克才够分。借个厨房秤帮我称一轮','仙林','学生活动中心',@seed_time - INTERVAL 11 HOUR,@seed_time + INTERVAL 13 HOUR,'FREE',NULL,NULL,'称十个饺子用掉的馅，报个总重','IN_PROGRESS',@seed_time - INTERVAL 23 HOUR,@seed_time - INTERVAL 21 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 8 HOUR),
  (100,9,13,'AGENCY','DIRECT_ACCEPT','打气筒漏气了帮我换根管子','接口裂了，网上买的软管刚到，我手上没合适的扳手，求带一把','仙林','车棚',@seed_time - INTERVAL 33 HOUR,@seed_time + INTERVAL 15 HOUR,'ONLINE',14,NULL,'换上试试能不能打进去','IN_PROGRESS',@seed_time - INTERVAL 45 HOUR,@seed_time - INTERVAL 43 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 14 HOUR);

INSERT INTO tasks(id,requester_id,provider_id,category,matching_mode,title,description,campus,location,deadline,delivery_deadline,
                  reward_type,reward_amount,completion_standard,status,created_at,accepted_at,completed_at,cancelled_at,cancellation_reason,updated_at) VALUES
  (125,2,3,'TUTORING','APPLICATION','数据库期末复习求带一小时','前半学期的SQL还行，后面事务和调度那两章跟不上了。想找学过的同学带我把笔记理一遍，再做两道题。我带教材和错题本','仙林','杜厦三楼讨论区',@seed_time - INTERVAL 39 HOUR,@seed_time - INTERVAL 22 HOUR,'ONLINE',12,'一起复习事务隔离和并发调度，做完两道练习','COMPLETED',@seed_time - INTERVAL 49 HOUR,@seed_time - INTERVAL 45 HOUR,@seed_time - INTERVAL 30 HOUR,NULL,NULL,@seed_time - INTERVAL 30 HOUR),
  (126,10,NULL,'AGENCY','APPLICATION','帮忙把一箱教材从四组团搬下楼','考完想把这些书一起寄回家，太沉了可以分两趟。','仙林','四组团宿舍门口',@seed_time - INTERVAL 22 HOUR,@seed_time - INTERVAL 19 HOUR,
   'ONLINE',10,'连箱子一起搬到楼下。','CANCELLED',@seed_time - INTERVAL 41 HOUR,NULL,NULL,@seed_time - INTERVAL 29 HOUR,'REQUESTER_CANCELLED',@seed_time - INTERVAL 29 HOUR),
  (127,32,34,'AGENCY','DIRECT_ACCEPT','找个会骑车的陪我试下二手山地车','在车棚见，帮我看下刹车和变速，再决定买不买。','苏州','宿舍区车棚',@seed_time - INTERVAL 71 HOUR,@seed_time - INTERVAL 66 HOUR,
   'ONLINE',15,'试骑一圈，告诉我车况。','CANCELLED',@seed_time - INTERVAL 90 HOUR,@seed_time - INTERVAL 87 HOUR,NULL,@seed_time - INTERVAL 61 HOUR,'NO_FAULT_RELEASE',@seed_time - INTERVAL 61 HOUR),
  (128,3,2,'AGENCY','DIRECT_ACCEPT','帮忙试一下教室的投影转接头','这次换了教室，麻烦把电脑接上放一页幻灯片，确认后排能看见。','仙林','教学楼一楼',@seed_time - INTERVAL 17 HOUR,@seed_time + INTERVAL 16 HOUR,
   'FREE',NULL,'报一下试的教室号和投屏结果。','IN_PROGRESS',@seed_time - INTERVAL 23 HOUR,@seed_time - INTERVAL 19 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 8 HOUR),
  (129,31,33,'AGENCY','DIRECT_ACCEPT','排练室帮忙录一遍和声','两个人声分轨录，录音机在我这，给你留好。','浦口','排练室',@seed_time - INTERVAL 9 HOUR,@seed_time + INTERVAL 8 HOUR,
   'ONLINE',18,'主唱和和声各一轨，分别留五秒底噪。','DISPUTED',@seed_time - INTERVAL 25 HOUR,@seed_time - INTERVAL 22 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 5 HOUR);

INSERT INTO task_drafts(id,requester_id,category,matching_mode,title,description,campus,location) VALUES
  (5,6,'AGENCY','APPLICATION','收个能带进考场的计算器','先问下助教能不能用这个型号','仙林','物理楼'),
  (6,2,'ERRAND','DIRECT_ACCEPT','求捎一份开卷笔记','还差两页没排完，印好再发','仙林','杜厦打印区');

INSERT INTO task_drafts(id,requester_id,category,matching_mode,title,description,campus,location) VALUES
  (7,3,'AGENCY','APPLICATION','借一套内六角装椅子','先翻一下宿舍柜子','仙林','四组团'),
  (8,31,'AGENCY','APPLICATION','借个变调夹','下次排练问问谁有多的','浦口','排练厅'),
  (9,34,'AGENCY','APPLICATION','学术人格录屏找个配音','等入围结果再说，普通话就行','苏州','西区'),
  (10,2,'AGENCY','APPLICATION','帮称一下行李箱','实习的电脑带不带还没定','仙林','宿舍楼下'),
  (11,5,'AGENCY','APPLICATION','约一组冬日毕业照','看下周天气再约','仙林','二源广场');

INSERT INTO task_drafts(id,requester_id,category,matching_mode,title,description,campus,location,created_at,updated_at) VALUES
  (12,2,'ERRAND','DIRECT_ACCEPT','带个登机箱到四组团','等卖家说下几点在，我这边还有两节课。','仙林','杜厦门口',@seed_time - INTERVAL 4 HOUR,@seed_time - INTERVAL 3 HOUR),
  (13,17,'TUTORING','APPLICATION','组会前找个听众','怕大家听到一半就不知道我在说啥了，想先试讲一遍。','仙林',NULL,@seed_time - INTERVAL 9 MINUTE,@seed_time - INTERVAL 7 MINUTE),
  (14,32,'ERRAND','DIRECT_ACCEPT','帮取两份打印好的简历',NULL,'苏州',NULL,@seed_time - INTERVAL 27 HOUR,@seed_time - INTERVAL 22 HOUR);

INSERT INTO task_applications(id,task_id,applicant_id,message,status,created_at,handled_at) VALUES
  (1,2,4,'我也要去办场地报销，顺手的事','ACCEPTED',@seed_time - INTERVAL 71 HOUR,@seed_time - INTERVAL 70 HOUR),
  (2,4,6,'有车筐，刚好路过印店','ACCEPTED',@seed_time - INTERVAL 127 HOUR,@seed_time - INTERVAL 126 HOUR),
  (3,8,21,'建筑系天天跟缩印打交道，带电脑我教你','PENDING',@seed_time - INTERVAL 8 HOUR,NULL),
  (4,8,5,'去年开卷自己排过两页，我那份也带来对比一下','PENDING',@seed_time - INTERVAL 3 HOUR,NULL),
  (5,8,10,'抱歉晚上改成随堂考了，赶不过去','WITHDRAWN',@seed_time - INTERVAL 9 HOUR,@seed_time - INTERVAL 5 HOUR),
  (6,13,3,'有一根传过照片的，晚点带过去','PENDING',@seed_time - INTERVAL 3 HOUR,NULL);

INSERT INTO task_applications(id,task_id,applicant_id,message,status,created_at) VALUES
  (7,52,34,'我也在苏州，要不要一起把上机那套过一下？','PENDING',@seed_time - INTERVAL 22 MINUTE),
  (8,54,19,'有70-200，能站篮架后面拍不','PENDING',@seed_time - INTERVAL 101 MINUTE),
  (9,54,9,'能当场拷卡，你带个读卡器吧','PENDING',@seed_time - INTERVAL 77 MINUTE),
  (10,54,2,'我有微单和长焦，能拍最后半小时','PENDING',@seed_time - INTERVAL 32 MINUTE),
  (11,56,2,'我拍过一箱，找张白纸垫着试试','PENDING',@seed_time - INTERVAL 192 MINUTE),
  (12,58,31,'我正好还没吃饭哈哈','PENDING',@seed_time - INTERVAL 77 MINUTE),
  (13,61,17,'我以前也有这个问题，能帮你从侧面拍一小段慢动作。','PENDING',@seed_time - INTERVAL 188 MINUTE),
  (14,62,14,'我下午在隔壁教室，可以过去。','PENDING',@seed_time - INTERVAL 90 MINUTE),
  (15,62,4,'上次给商品展示补过光，我还有一块小反光板。','PENDING',@seed_time - INTERVAL 76 MINUTE),
  (16,64,33,'我带一副监听耳机来，可以对照你的试。','PENDING',@seed_time - INTERVAL 188 MINUTE),
  (17,66,6,'有一块能按分圈的表，我帮你们记。','PENDING',@seed_time - INTERVAL 560 MINUTE),
  (18,68,34,'六分半没问题，明早就行','PENDING',@seed_time - INTERVAL 730 MINUTE),
  (19,70,9,'车筐正好能放两捆书，我还带一条松紧带。','PENDING',@seed_time - INTERVAL 155 MINUTE),
  (20,71,7,'那边上午有合唱团，我下午陪你去听一下。','PENDING',@seed_time - INTERVAL 900 MINUTE),
  (21,74,18,'我手机能拍240帧，能借到小架子','PENDING',@seed_time - INTERVAL 690 MINUTE),
  (22,75,12,'我平时也从木栈道散步过去，想跟着认认鸟。','PENDING',@seed_time - INTERVAL 389 MINUTE);

INSERT INTO task_applications(id,task_id,applicant_id,message,status,created_at) VALUES
  (23,102,3,'明晚七点没问题，我在四组团','PENDING',@seed_time - INTERVAL 17 MINUTE),
  (24,102,15,'七点半到行嘛？我下课过来','PENDING',@seed_time - INTERVAL 7 MINUTE),
  (25,104,33,'会一点钢琴，可以先发我听下嘛','PENDING',@seed_time - INTERVAL 35 MINUTE),
  (26,106,4,'实习做过一个月用研，明天下午三点以后都可以。','PENDING',@seed_time - INTERVAL 71 MINUTE),
  (27,108,32,'之前修过自己的68键，晚上跑完步来找你','PENDING',@seed_time - INTERVAL 110 MINUTE),
  (28,109,2,'我这有两套，都是165的，你要不要先试一下？','PENDING',@seed_time - INTERVAL 97 MINUTE),
  (29,109,12,'衣服有，帽子得问下室友。','PENDING',@seed_time - INTERVAL 95 MINUTE),
  (30,111,15,'明晚能来，正好我二外选的法语','PENDING',@seed_time - INTERVAL 141 MINUTE),
  (31,116,5,'我有240帧的手机，几点开跑？','PENDING',@seed_time - INTERVAL 381 MINUTE),
  (32,118,18,'社统刚考完，可以线上带着做一遍','PENDING',@seed_time - INTERVAL 417 MINUTE),
  (33,121,32,'我有车但筐装不下三个，能分两趟吗','PENDING',@seed_time - INTERVAL 613 MINUTE),
  (34,122,7,'周三六点我刚好在隔壁，下课就来。','PENDING',@seed_time - INTERVAL 409 MINUTE),
  (35,122,24,'周五午休？以前参加过英文辩论','PENDING',@seed_time - INTERVAL 311 MINUTE),
  (36,123,31,'我自己那台调过，晚上排练前过来吧','PENDING',@seed_time - INTERVAL 710 MINUTE);

INSERT INTO task_applications(id,task_id,applicant_id,message,status,created_at,handled_at) VALUES
  (37,125,3,'我带上学期的复习提纲，周五之前都能约','ACCEPTED',@seed_time - INTERVAL 47 HOUR,@seed_time - INTERVAL 45 HOUR),
  (38,125,17,'上学期刚学过，可以约周末上午。','REJECTED',@seed_time - INTERVAL 46 HOUR,@seed_time - INTERVAL 45 HOUR),
  (39,126,2,'我有露营车，几点下楼啊','CANCELLED',@seed_time - INTERVAL 35 HOUR,@seed_time - INTERVAL 29 HOUR);

INSERT INTO task_applications(id,task_id,applicant_id,message,status,created_at) VALUES
  (40,130,34,'我有14寸的联想，明天能带去教室','PENDING',@seed_time - INTERVAL 4 MINUTE),
  (41,130,33,'你们能开远程吗？我的笔记本也是14寸','PENDING',@seed_time - INTERVAL 3 MINUTE),
  (42,131,10,'中文系，有校对经验','PENDING',@seed_time - INTERVAL 12 MINUTE),
  (43,131,23,'今晚能看完','PENDING',@seed_time - INTERVAL 9 MINUTE),
  (44,132,3,'我平时管社团会议，有转接头，能提前来','PENDING',@seed_time - INTERVAL 8 MINUTE),
  (45,133,8,'可以先发我听下','PENDING',@seed_time - INTERVAL 65 MINUTE),
  (46,133,31,'我有降噪的软件可以试试','PENDING',@seed_time - INTERVAL 46 MINUTE),
  (47,134,6,'我有便携烙铁，明天中午在电子楼','PENDING',@seed_time - INTERVAL 12 MINUTE),
  (48,135,18,'用研方向可以吗','PENDING',@seed_time - INTERVAL 145 MINUTE),
  (49,135,4,'投商分的，晚上有空','PENDING',@seed_time - INTERVAL 92 MINUTE),
  (50,137,33,'我会logic','PENDING',@seed_time - INTERVAL 21 MINUTE),
  (51,139,32,'小米的行吗','PENDING',@seed_time - INTERVAL 301 MINUTE);

INSERT INTO task_applications(id,task_id,applicant_id,message,status,created_at) VALUES
  (52,141,22,'我床上有一个','PENDING',@seed_time - INTERVAL 6 MINUTE),
  (53,141,9,'三脚架可以吗','PENDING',@seed_time - INTERVAL 3 MINUTE),
  (54,142,17,'我正好要去浦口排练 具体几点呀','PENDING',@seed_time - INTERVAL 13 MINUTE),
  (55,142,33,'我就在隔壁排练','PENDING',@seed_time - INTERVAL 8 MINUTE),
  (56,143,32,'可以，苏州校区的收吗','PENDING',@seed_time - INTERVAL 26 MINUTE);

INSERT INTO completion_proofs(id,delivery_deadline,task_id,submitter_id,description,submitted_at) VALUES
  (1,(SELECT delivery_deadline FROM tasks WHERE id=1),1,3,'六张都在，逸夫楼连廊交的。清单拍给你了。',@seed_time - INTERVAL 149 HOUR),
  (2,(SELECT delivery_deadline FROM tasks WHERE id=2),2,4,'只拿到204的回执，206窗口说没查到。',@seed_time - INTERVAL 65 HOUR),
  (3,(SELECT delivery_deadline FROM tasks WHERE id=10),10,3,'杜厦打印机旁边交给你了，三本都有绿便签。',@seed_time - INTERVAL 2 HOUR);
INSERT INTO completion_proof_files(proof_id,file_id,sort_order) VALUES(1,30,0);
INSERT INTO task_disputes(id,task_id,initiator_id,initiator_role,reason,status,
                          ruling,ruling_note,handler_id,created_at,handled_at) VALUES
  (1,2,3,'REQUESTER','借用单有两间教室，回执上只有 204。想请值班员核对 206 是否录入；如果没有，我们得换一间做分组装配。','OPEN',NULL,NULL,NULL,@seed_time - INTERVAL 63 HOUR,NULL),
  (2,4,5,'REQUESTER','彩排结束时侧门没有收到节目单。印店确认两包已经取走，场务只能临时用手机稿报幕。','RESOLVED','PROVIDER_BREACH','核对印店取件记录与侧门交接表后，确认未在约定时间送达，两包节目单由社团次日取回。',1,@seed_time - INTERVAL 117 HOUR,@seed_time - INTERVAL 103 HOUR);
INSERT INTO task_disputes(id,task_id,initiator_id,initiator_role,reason,status,ruling,ruling_note,handler_id,created_at,handled_at) VALUES
  (3,127,34,'PROVIDER','我到车棚才知道卖家已经把车卖了，没法试骑。发布人想先等卖家回消息，麻烦平台处理。','RESOLVED','NO_FAULT_RELEASE','双方确认车辆已售，没有试骑或交接，任务无法继续。取消任务并退还托管积分。',1,@seed_time - INTERVAL 70 HOUR,@seed_time - INTERVAL 61 HOUR),
  (4,129,33,'PROVIDER','录完按主唱和和声交了两个文件。对方说只听到一轨，想请平台核对原来的分轨要求和提交说明。','OPEN',NULL,NULL,NULL,@seed_time - INTERVAL 5 HOUR,NULL);

INSERT INTO task_dispute_files(dispute_id,file_id,uploader_id,note,created_at)
VALUES(1,31,3,'借用联写有 204 和 206，请与窗口回执核对。',@seed_time - INTERVAL 63 HOUR);

INSERT INTO task_histories(task_id,operator_id,event_type,to_status,created_at)
SELECT id, requester_id, 'CREATED', IF(status IN ('PENDING_REVIEW','REJECTED'),'PENDING_REVIEW','OPEN'), created_at
FROM tasks;
INSERT INTO task_histories(task_id,operator_id,event_type,from_status,to_status,created_at) VALUES
  (6,6,'CANCELLED','OPEN','CANCELLED',@seed_time - INTERVAL 50 HOUR),
  (7,1,'REJECTED','PENDING_REVIEW','REJECTED',@seed_time - INTERVAL 95 HOUR),
  (1,3,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 151 HOUR),
  (1,3,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 149 HOUR),
  (1,2,'COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 148 HOUR),
  (2,3,'APPLICATION_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 70 HOUR),
  (2,4,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 65 HOUR),
  (2,3,'DISPUTE_OPENED','PENDING_CONFIRMATION','DISPUTED',@seed_time - INTERVAL 63 HOUR),
  (4,5,'APPLICATION_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 126 HOUR),
  (4,5,'DISPUTE_OPENED','IN_PROGRESS','DISPUTED',@seed_time - INTERVAL 117 HOUR),
  (4,1,'DISPUTE_RESOLVED','DISPUTED','CANCELLED',@seed_time - INTERVAL 103 HOUR),
  (9,17,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 4 HOUR),
  (10,3,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 7 HOUR),
  (10,3,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 2 HOUR);
INSERT INTO reviews(id,task_id,reviewer_id,reviewee_id,reviewee_role,rating,comment,created_at)
VALUES (1,1,2,3,'PROVIDER',5,'真借到了硬板！一张都没折，谢谢',@seed_time - INTERVAL 145 HOUR);

INSERT INTO completion_proofs(id,task_id,submitter_id,delivery_deadline,description,submitted_at,rejected_at,reject_reason) VALUES
  (4,77,5,@seed_time - INTERVAL 156 HOUR,'四张传好了，最后一张署名我裁掉了',@seed_time - INTERVAL 186 HOUR,NULL,NULL),
  (5,78,2,@seed_time - INTERVAL 246 HOUR,'登录没事，上传完弹窗关不掉，图发了',@seed_time - INTERVAL 276 HOUR,NULL,NULL),
  (6,79,33,@seed_time - INTERVAL 122 HOUR,'四五两首反了，最后一个返场没写在上面',@seed_time - INTERVAL 152 HOUR,NULL,NULL),
  (7,80,32,@seed_time - INTERVAL 176 HOUR,'孔径6，中心距32，单位毫米',@seed_time - INTERVAL 206 HOUR,NULL,NULL),
  (8,81,9,@seed_time - INTERVAL 285 HOUR,'侧面视频发你了，最后十米有人挡了一下',@seed_time - INTERVAL 315 HOUR,NULL,NULL),
  (9,82,3,@seed_time - INTERVAL 424 HOUR,'换我的线红灯亮了，原线拿掉没反应',@seed_time - INTERVAL 454 HOUR,NULL,NULL),
  (10,83,21,@seed_time - INTERVAL 123 HOUR,'发了两段，中间手机跳了个提醒',@seed_time - INTERVAL 153 HOUR,NULL,NULL),
  (11,84,2,@seed_time - INTERVAL 214 HOUR,'两台都听得到，你的左耳声音小一点',@seed_time - INTERVAL 244 HOUR,NULL,NULL),
  (12,85,13,@seed_time - INTERVAL 55 HOUR,'两个卡住了，另两个是静音轴没坏，弄好了',@seed_time - INTERVAL 85 HOUR,NULL,NULL),
  (13,86,10,@seed_time - INTERVAL 38 HOUR,'新版十二本，旧版三本单放了',@seed_time - INTERVAL 68 HOUR,NULL,NULL),
  (14,87,31,@seed_time - INTERVAL 217 HOUR,'18秒，54秒，还有1分58秒那句前面',@seed_time - INTERVAL 247 HOUR,NULL,NULL),
  (15,88,34,@seed_time - INTERVAL 498 HOUR,'视频两个角度都发了，终点那条是竖的',@seed_time - INTERVAL 528 HOUR,NULL,NULL),
  (16,89,3,@seed_time - INTERVAL 96 HOUR,'同步软件反复自己启动，带你看了下启动项',@seed_time - INTERVAL 126 HOUR,NULL,NULL),
  (17,90,4,@seed_time - INTERVAL 169 HOUR,'按时间排好了，十二段，表格发你了',@seed_time - INTERVAL 199 HOUR,NULL,NULL),
  (18,91,12,@seed_time + INTERVAL 10 HOUR,'借完书还我了，线也在',@seed_time - INTERVAL 20 HOUR,NULL,NULL),
  (19,94,17,@seed_time + INTERVAL 7 HOUR,'最下面的按钮被输入框挡了一半，收键盘能点',@seed_time - INTERVAL 8 HOUR,@seed_time - INTERVAL 5 HOUR,'哪款手机呀？麻烦补一下型号和浏览器，我好复现。'),
  (20,95,33,@seed_time - INTERVAL 10 HOUR,'三支能用，两支要换电池。',@seed_time - INTERVAL 13 HOUR,@seed_time - INTERVAL 4 HOUR,'麻烦标上编号，方便下一场音响组来换电池。'),
  (21,95,33,@seed_time + INTERVAL 20 HOUR,'一、三、四号正常。二号和五号电量不足，已贴纸条分开放。',@seed_time - INTERVAL 2 HOUR,NULL,NULL);
INSERT INTO completion_proofs(id,task_id,submitter_id,delivery_deadline,description,submitted_at,rejected_at,reject_reason) VALUES
  (22,125,3,@seed_time - INTERVAL 22 HOUR,'两道都讲完了。第一题有环，第二题你自己排出来的 2、1、3 是对的。',@seed_time - INTERVAL 31 HOUR,NULL,NULL),
  (23,128,2,@seed_time + INTERVAL 5 HOUR,'接上了，后排看字也挺清楚。',@seed_time - INTERVAL 11 HOUR,@seed_time - INTERVAL 8 HOUR,'你试的是哪间呀？这层有两间，麻烦补下门牌号。'),
  (24,129,33,@seed_time + INTERVAL 8 HOUR,'两条轨分别导出成 lead.wav 和 harmony.wav，开头都留了五秒空白录音，放在录音机卡里了。',@seed_time - INTERVAL 7 HOUR,NULL,NULL);

INSERT INTO task_negotiations(id,task_id,initiator_id,reason,status,created_at,expires_at,handler_id,handled_at,rejection_reason) VALUES
  (1,92,9,'车锁卡死了，等师傅过来估计就赶不上东门那家关门了，能换个人吗？','PENDING',@seed_time - INTERVAL 3 HOUR,@seed_time + INTERVAL 21 HOUR,NULL,NULL,NULL),
  (2,93,5,'教室换到楼下，那里有无线投屏，不用借线了。','ACCEPTED',@seed_time - INTERVAL 56 HOUR,@seed_time - INTERVAL 32 HOUR,3,@seed_time - INTERVAL 55 HOUR,NULL),
  (3,99,2,'厨房秤被借去做蛋糕了，我手里这个没电，怕赶不上了。','REJECTED',@seed_time - INTERVAL 10 HOUR,@seed_time + INTERVAL 14 HOUR,12,@seed_time - INTERVAL 8 HOUR,'刚问了隔壁组，说马上还，下午还能试。'),
  (4,100,13,'工具盒里没有找到匹配的扳手。','WITHDRAWN',@seed_time - INTERVAL 16 HOUR,@seed_time + INTERVAL 8 HOUR,13,@seed_time - INTERVAL 14 HOUR,NULL);
INSERT INTO task_histories(task_id,operator_id,event_type,from_status,to_status,created_at,note,negotiation_id,original_deadline,new_deadline) VALUES
  (77,5,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 190 HOUR,NULL,NULL,NULL,NULL),
  (77,5,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 186 HOUR,NULL,NULL,NULL,NULL),
  (77,2,'COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 184 HOUR,NULL,NULL,NULL,NULL),
  (78,2,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 280 HOUR,NULL,NULL,NULL,NULL),
  (78,2,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 276 HOUR,NULL,NULL,NULL,NULL),
  (78,3,'COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 274 HOUR,NULL,NULL,NULL,NULL),
  (79,33,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 156 HOUR,NULL,NULL,NULL,NULL),
  (79,33,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 152 HOUR,NULL,NULL,NULL,NULL),
  (79,31,'COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 150 HOUR,NULL,NULL,NULL,NULL),
  (80,32,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 210 HOUR,NULL,NULL,NULL,NULL),
  (80,32,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 206 HOUR,NULL,NULL,NULL,NULL),
  (80,34,'COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 204 HOUR,NULL,NULL,NULL,NULL),
  (81,9,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 319 HOUR,NULL,NULL,NULL,NULL),
  (81,9,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 315 HOUR,NULL,NULL,NULL,NULL),
  (81,5,'COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 313 HOUR,NULL,NULL,NULL,NULL),
  (82,3,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 458 HOUR,NULL,NULL,NULL,NULL),
  (82,3,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 454 HOUR,NULL,NULL,NULL,NULL),
  (82,9,'COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 452 HOUR,NULL,NULL,NULL,NULL),
  (83,21,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 157 HOUR,NULL,NULL,NULL,NULL),
  (83,21,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 153 HOUR,NULL,NULL,NULL,NULL),
  (83,4,'COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 151 HOUR,NULL,NULL,NULL,NULL),
  (84,2,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 248 HOUR,NULL,NULL,NULL,NULL),
  (84,2,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 244 HOUR,NULL,NULL,NULL,NULL),
  (84,10,'COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 242 HOUR,NULL,NULL,NULL,NULL),
  (85,13,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 89 HOUR,NULL,NULL,NULL,NULL),
  (85,13,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 85 HOUR,NULL,NULL,NULL,NULL),
  (85,22,'COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 83 HOUR,NULL,NULL,NULL,NULL),
  (86,10,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 72 HOUR,NULL,NULL,NULL,NULL),
  (86,10,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 68 HOUR,NULL,NULL,NULL,NULL),
  (86,12,'COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 66 HOUR,NULL,NULL,NULL,NULL),
  (87,31,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 251 HOUR,NULL,NULL,NULL,NULL),
  (87,31,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 247 HOUR,NULL,NULL,NULL,NULL),
  (87,33,'COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 245 HOUR,NULL,NULL,NULL,NULL),
  (88,34,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 532 HOUR,NULL,NULL,NULL,NULL),
  (88,34,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 528 HOUR,NULL,NULL,NULL,NULL),
  (88,32,'COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 526 HOUR,NULL,NULL,NULL,NULL),
  (89,3,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 130 HOUR,NULL,NULL,NULL,NULL),
  (89,3,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 126 HOUR,NULL,NULL,NULL,NULL),
  (89,17,'COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 124 HOUR,NULL,NULL,NULL,NULL),
  (90,4,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 203 HOUR,NULL,NULL,NULL,NULL),
  (90,4,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 199 HOUR,NULL,NULL,NULL,NULL),
  (90,18,'COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 197 HOUR,NULL,NULL,NULL,NULL),
  (91,12,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 24 HOUR,NULL,NULL,NULL,NULL),
  (91,12,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 20 HOUR,NULL,NULL,NULL,NULL),
  (91,2,'COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 18 HOUR,NULL,NULL,NULL,NULL),
  (92,9,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 16 HOUR,NULL,NULL,NULL,NULL),
  (93,3,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 65 HOUR,NULL,NULL,NULL,NULL),
  (94,17,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 27 HOUR,NULL,NULL,NULL,NULL),
  (95,33,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 44 HOUR,NULL,NULL,NULL,NULL),
  (96,32,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 32 HOUR,NULL,NULL,NULL,NULL),
  (97,4,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 37 HOUR,NULL,NULL,NULL,NULL),
  (99,2,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 21 HOUR,NULL,NULL,NULL,NULL),
  (100,13,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 43 HOUR,NULL,NULL,NULL,NULL),
  (92,9,'NEGOTIATION_REQUESTED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 3 HOUR,'车锁卡死了，等师傅过来估计就赶不上东门那家关门了，能换个人吗？',1,NULL,NULL),
  (93,5,'NEGOTIATION_REQUESTED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 56 HOUR,'教室换到楼下，那里有无线投屏，不用借线了。',2,NULL,NULL),
  (93,3,'NEGOTIATION_ACCEPTED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 55 HOUR,NULL,2,NULL,NULL),
  (99,2,'NEGOTIATION_REQUESTED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 10 HOUR,'厨房秤被借去做蛋糕了，我手里这个没电，怕赶不上了。',3,NULL,NULL),
  (99,12,'NEGOTIATION_REJECTED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 8 HOUR,'刚问了隔壁组，说马上还，下午还能试。',3,NULL,NULL),
  (100,13,'NEGOTIATION_REQUESTED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 16 HOUR,'工具盒里没有找到匹配的扳手。',4,NULL,NULL),
  (100,13,'NEGOTIATION_WITHDRAWN','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 14 HOUR,NULL,4,NULL,NULL),
  (93,3,'CANCELLED','IN_PROGRESS','CANCELLED',@seed_time - INTERVAL 55 HOUR,'双方协商解除',NULL,NULL,NULL),
  (98,NULL,'CANCELLED','OPEN','CANCELLED',@seed_time - INTERVAL 59 HOUR,'招募到期',NULL,NULL,NULL),
  (96,34,'EXTENDED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 6 HOUR,'原型的结果页还没接好，改到明天再试。',NULL,@seed_time + INTERVAL 2 HOUR,@seed_time + INTERVAL 34 HOUR),
  (94,17,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 8 HOUR,NULL,NULL,NULL,NULL),
  (94,3,'COMPLETION_REJECTED','PENDING_CONFIRMATION','IN_PROGRESS',@seed_time - INTERVAL 5 HOUR,'哪款手机呀？麻烦补一下型号和浏览器，我好复现。',NULL,@seed_time + INTERVAL 7 HOUR,@seed_time + INTERVAL 19 HOUR),
  (95,33,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 13 HOUR,NULL,NULL,NULL,NULL),
  (95,31,'COMPLETION_REJECTED','PENDING_CONFIRMATION','IN_PROGRESS',@seed_time - INTERVAL 4 HOUR,'麻烦标上编号，方便下一场音响组来换电池。',NULL,@seed_time - INTERVAL 10 HOUR,@seed_time + INTERVAL 20 HOUR),
  (95,33,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 2 HOUR,NULL,NULL,NULL,NULL);
INSERT INTO reviews(id,task_id,reviewer_id,reviewee_id,reviewee_role,rating,comment,created_at) VALUES
  (2,77,2,5,'PROVIDER',5,'第三张比我拿扫描软件扫的清楚多了',@seed_time - INTERVAL 183 HOUR),
  (3,77,5,2,'REQUESTER',5,'提前夹好了页码，过去五分钟就拍完了',@seed_time - INTERVAL 182 HOUR),
  (4,78,3,2,'PROVIDER',5,'真有问题，幸好提前试了',@seed_time - INTERVAL 273 HOUR),
  (5,78,2,3,'REQUESTER',4,'找了两栋楼才找到你们，网站挺好看的',@seed_time - INTERVAL 272 HOUR),
  (6,79,31,33,'PROVIDER',4,'听得真快',@seed_time - INTERVAL 149 HOUR),
  (7,79,33,31,'REQUESTER',5,'连参考歌单都发了，很好找',@seed_time - INTERVAL 148 HOUR),
  (8,80,34,32,'PROVIDER',5,'刚试装了，能用！',@seed_time - INTERVAL 203 HOUR),
  (9,81,5,9,'PROVIDER',5,'剪进去刚刚好 谢啦',@seed_time - INTERVAL 312 HOUR),
  (10,81,9,5,'REQUESTER',5,'提前告诉我穿什么颜色，一眼就找到了',@seed_time - INTERVAL 311 HOUR),
  (11,82,9,3,'PROVIDER',5,'省得重买了',@seed_time - INTERVAL 451 HOUR),
  (12,82,3,9,'REQUESTER',5,'人到得很快',@seed_time - INTERVAL 450 HOUR),
  (13,83,4,21,'PROVIDER',3,'中间漏了几秒，后面能看清',@seed_time - INTERVAL 150 HOUR),
  (14,83,21,4,'REQUESTER',4,'等了会儿教室，其他都挺好',@seed_time - INTERVAL 149 HOUR),
  (15,84,10,2,'PROVIDER',5,'换副耳机就好了，谢了！',@seed_time - INTERVAL 241 HOUR),
  (16,84,2,10,'REQUESTER',5,'电池耳机全带了，直接就能试',@seed_time - INTERVAL 240 HOUR),
  (17,85,22,13,'PROVIDER',5,'还以为要赔一把键盘了',@seed_time - INTERVAL 82 HOUR),
  (18,86,12,10,'PROVIDER',4,'回去又在箱底翻出一本新的',@seed_time - INTERVAL 65 HOUR),
  (19,86,10,12,'REQUESTER',5,'人好，还给了我一本想找的书',@seed_time - INTERVAL 64 HOUR),
  (20,87,33,31,'PROVIDER',5,'剪完刚好两分钟，谢谢',@seed_time - INTERVAL 244 HOUR),
  (21,87,31,33,'REQUESTER',5,'说清楚要留哪几句了',@seed_time - INTERVAL 243 HOUR),
  (22,88,32,34,'PROVIDER',4,'最后那段很好笑，已经传群里了',@seed_time - INTERVAL 525 HOUR),
  (23,89,17,3,'PROVIDER',5,'没催我加内存条，关了以后确实好多了',@seed_time - INTERVAL 123 HOUR),
  (24,89,3,17,'REQUESTER',5,'报错时间都记下来了，省事',@seed_time - INTERVAL 122 HOUR),
  (25,90,18,4,'PROVIDER',2,'时间对的，中间跳了俩号没标',@seed_time - INTERVAL 196 HOUR);

INSERT INTO task_histories(task_id,operator_id,event_type,from_status,to_status,created_at,note,original_deadline,new_deadline) VALUES
  (125,2,'APPLICATION_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 45 HOUR,NULL,NULL,NULL),
  (125,3,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 31 HOUR,NULL,NULL,NULL),
  (125,2,'COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 30 HOUR,NULL,NULL,NULL),
  (126,10,'CANCELLED','OPEN','CANCELLED',@seed_time - INTERVAL 29 HOUR,NULL,NULL,NULL),
  (127,34,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 87 HOUR,NULL,NULL,NULL),
  (127,34,'DISPUTE_OPENED','IN_PROGRESS','DISPUTED',@seed_time - INTERVAL 70 HOUR,'我到车棚才知道卖家已经把车卖了，没法试骑。发布人想先等卖家回消息，麻烦平台处理。',NULL,NULL),
  (127,1,'DISPUTE_RESOLVED','DISPUTED','CANCELLED',@seed_time - INTERVAL 61 HOUR,'NO_FAULT_RELEASE',NULL,NULL),
  (128,2,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 19 HOUR,NULL,NULL,NULL),
  (128,2,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 11 HOUR,NULL,NULL,NULL),
  (128,3,'COMPLETION_REJECTED','PENDING_CONFIRMATION','IN_PROGRESS',@seed_time - INTERVAL 8 HOUR,'你试的是哪间呀？这层有两间，麻烦补下门牌号。',@seed_time + INTERVAL 5 HOUR,@seed_time + INTERVAL 16 HOUR),
  (129,33,'DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 22 HOUR,NULL,NULL,NULL),
  (129,33,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 7 HOUR,NULL,NULL,NULL),
  (129,33,'DISPUTE_OPENED','PENDING_CONFIRMATION','DISPUTED',@seed_time - INTERVAL 5 HOUR,'录完按主唱和和声交了两个文件。对方说只听到一轨，想请平台核对原来的分轨要求和提交说明。',NULL,NULL);

INSERT INTO reviews(id,task_id,reviewer_id,reviewee_id,reviewee_role,rating,comment,created_at) VALUES
  (26,125,2,3,'PROVIDER',5,'终于懂了！我之前一直把读读也连条边，怪不得每题都有环……',@seed_time - INTERVAL 29 HOUR),
  (27,125,3,2,'REQUESTER',4,'第一题图都画好了，省了不少时间。下回换个好找点的讨论室吧',@seed_time - INTERVAL 26 HOUR);

UPDATE tasks SET terms_version=2, updated_at=updated_at WHERE id IN (94,95,96,128);

INSERT INTO content_review_tickets(target_type,target_id,author_id,text_snapshot,file_ids,hit_reason,status,
                                   handler_id,decision_note,created_at,handled_at)
SELECT 'TASK',id,requester_id,
       JSON_MERGE_PATCH(JSON_OBJECT(),JSON_OBJECT(
           'title',title,'description',description,'campus',campus,'location',location,
           'deliveryLocation',delivery_location,'rewardDescription',reward_description,
           'completionStandard',completion_standard,'routeHint',route_hint,'termsVersion',CAST(terms_version AS CHAR))),
       JSON_ARRAY(),'签到',IF(status='REJECTED','REJECTED','PENDING'),IF(status='REJECTED',1,NULL),
       rejection_reason,created_at,IF(status='REJECTED',updated_at,NULL)
FROM tasks WHERE status IN ('PENDING_REVIEW','REJECTED');

INSERT INTO content_review_tickets(target_type,target_id,author_id,text_snapshot,file_ids,hit_reason,status,
                                   handler_id,decision_note,created_at,handled_at)
SELECT 'POST',p.id,p.author_id,JSON_OBJECT('title',p.title,'content',p.content,'tags',
       COALESCE((SELECT JSON_ARRAYAGG(tag) OVER (ORDER BY slot ROWS BETWEEN UNBOUNDED PRECEDING AND UNBOUNDED FOLLOWING)
                 FROM post_tags WHERE post_id=p.id LIMIT 1),JSON_ARRAY())),
       JSON_ARRAY(),'签到',CASE p.id WHEN 153 THEN 'APPROVED' WHEN 154 THEN 'REJECTED' ELSE 'PENDING' END,
       IF(p.status='PENDING_REVIEW',NULL,1),
       CASE p.id WHEN 153 THEN '志愿者本人到场登记，允许发布。' WHEN 154 THEN '讲座须本人到场签到，请勿找人代签。' END,
       p.created_at,IF(p.status='PENDING_REVIEW',NULL,p.created_at+INTERVAL 30 MINUTE)
FROM posts p WHERE p.status='PENDING_REVIEW' OR p.id IN (153,154);

INSERT INTO conversations(id,user_a_id,user_b_id,created_at) VALUES
  (1,2,3,@seed_time - INTERVAL 151 HOUR),(2,3,4,@seed_time - INTERVAL 70 HOUR),
  (3,2,21,@seed_time - INTERVAL 8 HOUR),(4,3,17,@seed_time - INTERVAL 4 HOUR);
INSERT INTO messages(id,conversation_id,sender_id,type,preview,content,file_id,created_at) VALUES
  (1,1,2,'TEXT','[任务]拿写着展签二校那个袋子，01到06都在吗',JSON_ARRAY(JSON_OBJECT('type','task','taskId',1),JSON_OBJECT('type','text','text','拿写着展签二校那个袋子，01到06都在吗')),NULL,@seed_time - INTERVAL 151 HOUR),
  (2,1,3,'IMAGE','展签交接的签收存根',JSON_ARRAY(JSON_OBJECT('type','text','text','展签交接的签收存根')),32,@seed_time - INTERVAL 149 HOUR),
  (3,1,2,'TEXT','收到！你垫的板子我去还吧',JSON_ARRAY(JSON_OBJECT('type','text','text','收到！你垫的板子我去还吧')),NULL,@seed_time - INTERVAL 148 HOUR),
  (4,2,3,'TEXT','[任务]204装配，206复查。能开在一张上也行，两个房号都要有',JSON_ARRAY(JSON_OBJECT('type','task','taskId',2),JSON_OBJECT('type','text','text','204装配，206复查。能开在一张上也行，两个房号都要有')),NULL,@seed_time - INTERVAL 69 HOUR),
  (5,2,4,'TEXT','只开了204的，刚换班说是查不到206。我先把这张交上去了',JSON_ARRAY(JSON_OBJECT('type','text','text','只开了204的，刚换班说是查不到206。我先把这张交上去了')),NULL,@seed_time - INTERVAL 65 HOUR),
  (6,2,3,'TEXT','那明天第二组去哪装啊……我把申请联也传了，等平台看下吧',JSON_ARRAY(JSON_OBJECT('type','text','text','那明天第二组去哪装啊……我把申请联也传了，等平台看下吧')),NULL,@seed_time - INTERVAL 63 HOUR),
  (7,3,21,'TEXT','[任务]原稿是pdf还是全是截图啊',JSON_ARRAY(JSON_OBJECT('type','task','taskId',8),JSON_OBJECT('type','text','text','原稿是pdf还是全是截图啊')),NULL,@seed_time - INTERVAL 7 HOUR),
  (8,3,2,'TEXT','平板导的pdf，我为了拼起来截了图……',JSON_ARRAY(JSON_OBJECT('type','text','text','平板导的pdf，我为了拼起来截了图……')),NULL,@seed_time - INTERVAL 5 HOUR),
  (9,3,21,'TEXT','别截图，原文件带来，打印的时候一张排多页就行',JSON_ARRAY(JSON_OBJECT('type','text','text','别截图，原文件带来，打印的时候一张排多页就行')),NULL,@seed_time - INTERVAL 3 HOUR),
  (10,4,17,'TEXT','[任务]合盖的时候接电源了吗',JSON_ARRAY(JSON_OBJECT('type','task','taskId',9),JSON_OBJECT('type','text','text','合盖的时候接电源了吗')),NULL,@seed_time - INTERVAL 3 HOUR),
  (11,4,3,'TEXT','接了，转接头也换过了，咱俩到时候拿同一根线试吧',JSON_ARRAY(JSON_OBJECT('type','text','text','接了，转接头也换过了，咱俩到时候拿同一根线试吧')),NULL,@seed_time - INTERVAL 2 HOUR);

INSERT INTO conversations(id,user_a_id,user_b_id,created_at) VALUES
  (5,2,9,@seed_time - INTERVAL 187 MINUTE),
  (6,3,13,@seed_time - INTERVAL 2130 MINUTE),
  (7,31,33,@seed_time - INTERVAL 248 MINUTE),
  (8,32,34,@seed_time - INTERVAL 372 MINUTE),
  (9,9,13,@seed_time - INTERVAL 319 MINUTE),
  (10,2,5,@seed_time - INTERVAL 9 MINUTE),
  (11,2,10,@seed_time - INTERVAL 413 MINUTE),
  (12,2,12,@seed_time - INTERVAL 512 MINUTE),
  (13,6,15,@seed_time - INTERVAL 380 MINUTE),
  (14,2,25,@seed_time - INTERVAL 47 MINUTE),
  (15,2,44,@seed_time - INTERVAL 1607 MINUTE);
INSERT INTO messages(id,conversation_id,sender_id,type,preview,content,created_at) VALUES
  (13,5,9,'TEXT','[任务]换锁的还没来，露营车晚点还能退不',JSON_ARRAY(JSON_OBJECT('type','task','taskId',92),JSON_OBJECT('type','text','text','换锁的还没来，露营车晚点还能退不')),@seed_time - INTERVAL 187 MINUTE),
  (14,5,2,'TEXT','我问问东门店里，你那边还要多久',JSON_ARRAY(JSON_OBJECT('type','text','text','我问问东门店里，你那边还要多久')),@seed_time - INTERVAL 182 MINUTE),
  (15,5,9,'TEXT','他刚说还要一个多钟头。我点了取消，你先找别人吧',JSON_ARRAY(JSON_OBJECT('type','text','text','他刚说还要一个多钟头。我点了取消，你先找别人吧')),@seed_time - INTERVAL 175 MINUTE),
  (16,6,3,'TEXT','[帖子]那根线留着没，我拿回去测下',JSON_ARRAY(JSON_OBJECT('type','post','postId',72),JSON_OBJECT('type','text','text','那根线留着没，我拿回去测下')),@seed_time - INTERVAL 2130 MINUTE),
  (17,6,13,'TEXT','留着，缠红胶带的那根',JSON_ARRAY(JSON_OBJECT('type','text','text','留着，缠红胶带的那根')),@seed_time - INTERVAL 2125 MINUTE),
  (18,6,3,'TEXT','成，我拿条新的跟你换',JSON_ARRAY(JSON_OBJECT('type','text','text','成，我拿条新的跟你换')),@seed_time - INTERVAL 2118 MINUTE),
  (19,6,13,'TEXT','放工具箱最上面了',JSON_ARRAY(JSON_OBJECT('type','text','text','放工具箱最上面了')),@seed_time - INTERVAL 2109 MINUTE),
  (20,7,31,'TEXT','[任务]没电的是几号来着',JSON_ARRAY(JSON_OBJECT('type','task','taskId',95),JSON_OBJECT('type','text','text','没电的是几号来着')),@seed_time - INTERVAL 248 MINUTE),
  (21,7,33,'TEXT','好像是2和5，我再去看眼',JSON_ARRAY(JSON_OBJECT('type','text','text','好像是2和5，我再去看眼')),@seed_time - INTERVAL 243 MINUTE),
  (22,7,31,'TEXT','帮我在任务里补一下，明天方便换',JSON_ARRAY(JSON_OBJECT('type','text','text','帮我在任务里补一下，明天方便换')),@seed_time - INTERVAL 236 MINUTE),
  (23,7,33,'TEXT','好了 旧电池也卸下来了',JSON_ARRAY(JSON_OBJECT('type','text','text','好了 旧电池也卸下来了')),@seed_time - INTERVAL 227 MINUTE),
  (24,8,32,'TEXT','[任务]现在点下一步一直转圈，是还没接好吗',JSON_ARRAY(JSON_OBJECT('type','task','taskId',96),JSON_OBJECT('type','text','text','现在点下一步一直转圈，是还没接好吗')),@seed_time - INTERVAL 372 MINUTE),
  (25,8,34,'TEXT','对，结果那页还在改。我把时间延了，明天再麻烦你试一下',JSON_ARRAY(JSON_OBJECT('type','text','text','对，结果那页还在改。我把时间延了，明天再麻烦你试一下')),@seed_time - INTERVAL 367 MINUTE),
  (26,8,32,'TEXT','ok 那我跑完步来',JSON_ARRAY(JSON_OBJECT('type','text','text','ok 那我跑完步来')),@seed_time - INTERVAL 360 MINUTE),
  (27,9,9,'TEXT','[帖子]我前胎比较宽，那个挡泥板多宽的',JSON_ARRAY(JSON_OBJECT('type','post','postId',57),JSON_OBJECT('type','text','text','我前胎比较宽，那个挡泥板多宽的')),@seed_time - INTERVAL 319 MINUTE),
  (28,9,13,'TEXT','等下 我量一下',JSON_ARRAY(JSON_OBJECT('type','text','text','等下 我量一下')),@seed_time - INTERVAL 314 MINUTE),
  (29,9,13,'TEXT','最宽七厘米多 你骑过来试试？',JSON_ARRAY(JSON_OBJECT('type','text','text','最宽七厘米多 你骑过来试试？')),@seed_time - INTERVAL 307 MINUTE),
  (30,9,9,'TEXT','好 那我吃完去东门',JSON_ARRAY(JSON_OBJECT('type','text','text','好 那我吃完去东门')),@seed_time - INTERVAL 298 MINUTE),
  (31,10,5,'TEXT','[帖子]你那个孔再往外挪一点，别打到耳朵了',JSON_ARRAY(JSON_OBJECT('type','post','postId',51),JSON_OBJECT('type','text','text','你那个孔再往外挪一点，别打到耳朵了')),@seed_time - INTERVAL 9 MINUTE),
  (32,10,2,'TEXT','好险 差点发去印了',JSON_ARRAY(JSON_OBJECT('type','text','text','好险 差点发去印了')),@seed_time - INTERVAL 6 MINUTE),
  (33,10,5,'TEXT','我还有俩透明卡套你也拿去吧',JSON_ARRAY(JSON_OBJECT('type','text','text','我还有俩透明卡套你也拿去吧')),@seed_time - INTERVAL 4 MINUTE),
  (34,11,10,'TEXT','[帖子]看了下，长日将尽是平装的，还要吗',JSON_ARRAY(JSON_OBJECT('type','post','postId',93),JSON_OBJECT('type','text','text','看了下，长日将尽是平装的，还要吗')),@seed_time - INTERVAL 413 MINUTE),
  (35,11,2,'TEXT','那我拿夜晚的潜水艇吧',JSON_ARRAY(JSON_OBJECT('type','text','text','那我拿夜晚的潜水艇吧')),@seed_time - INTERVAL 408 MINUTE),
  (36,11,10,'TEXT','成，我跟箱子一块带去',JSON_ARRAY(JSON_OBJECT('type','text','text','成，我跟箱子一块带去')),@seed_time - INTERVAL 401 MINUTE),
  (37,12,12,'TEXT','[任务]隔壁做蛋糕的那组说十分钟就把秤拿回来',JSON_ARRAY(JSON_OBJECT('type','task','taskId',99),JSON_OBJECT('type','text','text','隔壁做蛋糕的那组说十分钟就把秤拿回来')),@seed_time - INTERVAL 512 MINUTE),
  (38,12,2,'TEXT','好，那我下午去试包几个',JSON_ARRAY(JSON_OBJECT('type','text','text','好，那我下午去试包几个')),@seed_time - INTERVAL 507 MINUTE),
  (39,12,12,'TEXT','你先把空碗放上去归零哈',JSON_ARRAY(JSON_OBJECT('type','text','text','你先把空碗放上去归零哈')),@seed_time - INTERVAL 500 MINUTE),
  (40,13,6,'TEXT','[帖子]下周日九点？我带筐球来',JSON_ARRAY(JSON_OBJECT('type','post','postId',65),JSON_OBJECT('type','text','text','下周日九点？我带筐球来')),@seed_time - INTERVAL 380 MINUTE),
  (41,13,15,'TEXT','对，西门见，我去借拍子',JSON_ARRAY(JSON_OBJECT('type','text','text','对，西门见，我去借拍子')),@seed_time - INTERVAL 375 MINUTE),
  (42,14,25,'TEXT','[帖子]想再试印几张明信片，能匀五张卡纸吗',JSON_ARRAY(JSON_OBJECT('type','post','postId',54),JSON_OBJECT('type','text','text','想再试印几张明信片，能匀五张卡纸吗')),@seed_time - INTERVAL 47 MINUTE),
  (43,14,2,'TEXT','有白的和米黄的',JSON_ARRAY(JSON_OBJECT('type','text','text','有白的和米黄的')),@seed_time - INTERVAL 42 MINUTE),
  (44,14,25,'TEXT','白的吧，我把上回借的夹子顺便带去',JSON_ARRAY(JSON_OBJECT('type','text','text','白的吧，我把上回借的夹子顺便带去')),@seed_time - INTERVAL 35 MINUTE),
  (45,15,44,'TEXT','[帖子]手账有需要团购吗',JSON_ARRAY(JSON_OBJECT('type','post','postId',88),JSON_OBJECT('type','text','text','手账有需要团购吗')),@seed_time - INTERVAL 1607 MINUTE),
  (46,15,2,'TEXT','不用了 就买一本',JSON_ARRAY(JSON_OBJECT('type','text','text','不用了 就买一本')),@seed_time - INTERVAL 1602 MINUTE),
  (47,15,44,'TEXT','我们整箱订有折扣，进群每天都有报价',JSON_ARRAY(JSON_OBJECT('type','text','text','我们整箱订有折扣，进群每天都有报价')),@seed_time - INTERVAL 1595 MINUTE),
  (48,15,2,'TEXT','不需要 别再发了',JSON_ARRAY(JSON_OBJECT('type','text','text','不需要 别再发了')),@seed_time - INTERVAL 1586 MINUTE),
  (49,15,44,'TEXT','这周的团购单先看看呗',JSON_ARRAY(JSON_OBJECT('type','text','text','这周的团购单先看看呗')),@seed_time - INTERVAL 1575 MINUTE);

INSERT INTO conversations(id,user_a_id,user_b_id,created_at) VALUES
  (17,4,36,@seed_time - INTERVAL 50 MINUTE),
  (18,4,7,@seed_time - INTERVAL 39 MINUTE),
  (19,6,9,@seed_time - INTERVAL 135 MINUTE),
  (20,31,38,@seed_time - INTERVAL 432 MINUTE),
  (21,32,37,@seed_time - INTERVAL 109 MINUTE),
  (22,32,42,@seed_time - INTERVAL 81 MINUTE),
  (23,9,12,@seed_time - INTERVAL 8191 MINUTE),
  (24,17,22,@seed_time - INTERVAL 610 MINUTE),
  (25,10,14,@seed_time - INTERVAL 208 MINUTE),
  (26,2,17,@seed_time - INTERVAL 3007 MINUTE),
  (27,5,27,@seed_time - INTERVAL 6274 MINUTE),
  (28,6,43,@seed_time - INTERVAL 1992 MINUTE),
  (29,8,41,@seed_time - INTERVAL 1162 MINUTE);

INSERT INTO messages(id,conversation_id,sender_id,type,preview,content,created_at) VALUES
  (50,4,3,'TEXT','[帖子]我上学期看过这篇，笔记要不',JSON_ARRAY(JSON_OBJECT('type','post','postId',112),JSON_OBJECT('type','text','text','我上学期看过这篇，笔记要不')),@seed_time - INTERVAL 30 MINUTE),
  (51,4,17,'TEXT','要！！谢谢',JSON_ARRAY(JSON_OBJECT('type','text','text','要！！谢谢')),@seed_time - INTERVAL 29 MINUTE),
  (52,4,17,'TEXT','发站内就好',JSON_ARRAY(JSON_OBJECT('type','text','text','发站内就好')),@seed_time - INTERVAL 26 MINUTE),
  (53,4,3,'TEXT','[任务]你明晚还缺人吗 我正好在四组团',JSON_ARRAY(JSON_OBJECT('type','task','taskId',102),JSON_OBJECT('type','text','text','你明晚还缺人吗 我正好在四组团')),@seed_time - INTERVAL 17 MINUTE),
  (54,4,17,'TEXT','缺的，七点可以吧？',JSON_ARRAY(JSON_OBJECT('type','text','text','缺的，七点可以吧？')),@seed_time - INTERVAL 11 MINUTE),
  (55,17,36,'TEXT','[帖子]160行的话我带电脑来',JSON_ARRAY(JSON_OBJECT('type','post','postId',114),JSON_OBJECT('type','text','text','160行的话我带电脑来')),@seed_time - INTERVAL 50 MINUTE),
  (56,17,4,'TEXT','170吧，把我那根两米的线也给你',JSON_ARRAY(JSON_OBJECT('type','text','text','170吧，把我那根两米的线也给你')),@seed_time - INTERVAL 48 MINUTE),
  (57,17,36,'TEXT','你能搬下来不 我手里还有电脑',JSON_ARRAY(JSON_OBJECT('type','text','text','你能搬下来不 我手里还有电脑')),@seed_time - INTERVAL 41 MINUTE),
  (58,17,4,'TEXT','找了个带车的，还没人接，我先拿件厚衣服裹一下',JSON_ARRAY(JSON_OBJECT('type','text','text','找了个带车的，还没人接，我先拿件厚衣服裹一下')),@seed_time - INTERVAL 32 MINUTE),
  (59,17,36,'TEXT','我这边有露营车！实在不行我拖过去',JSON_ARRAY(JSON_OBJECT('type','text','text','我这边有露营车！实在不行我拖过去')),@seed_time - INTERVAL 19 MINUTE),
  (60,18,4,'TEXT','[帖子]周四六点半南园门口碰头？',JSON_ARRAY(JSON_OBJECT('type','post','postId',118),JSON_OBJECT('type','text','text','周四六点半南园门口碰头？')),@seed_time - INTERVAL 39 MINUTE),
  (61,18,7,'TEXT','可能得七点，六点才下班',JSON_ARRAY(JSON_OBJECT('type','text','text','可能得七点，六点才下班')),@seed_time - INTERVAL 31 MINUTE),
  (62,18,4,'TEXT','行，那个小碗菜我也想试下',JSON_ARRAY(JSON_OBJECT('type','text','text','行，那个小碗菜我也想试下')),@seed_time - INTERVAL 20 MINUTE),
  (63,19,9,'TEXT','[帖子]货架管粗一点能扣上吗',JSON_ARRAY(JSON_OBJECT('type','post','postId',21),JSON_OBJECT('type','text','text','货架管粗一点能扣上吗')),@seed_time - INTERVAL 135 MINUTE),
  (64,19,6,'TEXT','多粗',JSON_ARRAY(JSON_OBJECT('type','text','text','多粗')),@seed_time - INTERVAL 133 MINUTE),
  (65,19,9,'TEXT','比圆珠笔粗一点点',JSON_ARRAY(JSON_OBJECT('type','text','text','比圆珠笔粗一点点')),@seed_time - INTERVAL 129 MINUTE),
  (66,19,6,'TEXT','你直接骑来吧我给你装一下看看',JSON_ARRAY(JSON_OBJECT('type','text','text','你直接骑来吧我给你装一下看看')),@seed_time - INTERVAL 71 MINUTE),
  (67,20,38,'TEXT','[帖子]是降到G吗',JSON_ARRAY(JSON_OBJECT('type','post','postId',126),JSON_OBJECT('type','text','text','是降到G吗')),@seed_time - INTERVAL 432 MINUTE),
  (68,20,31,'TEXT','我把谱子拿出来看下',JSON_ARRAY(JSON_OBJECT('type','text','text','我把谱子拿出来看下')),@seed_time - INTERVAL 423 MINUTE),
  (69,20,31,'TEXT','对，G，间奏有一段是我自己加的',JSON_ARRAY(JSON_OBJECT('type','text','text','对，G，间奏有一段是我自己加的')),@seed_time - INTERVAL 410 MINUTE),
  (70,20,38,'TEXT','好，周五几点排',JSON_ARRAY(JSON_OBJECT('type','text','text','好，周五几点排')),@seed_time - INTERVAL 371 MINUTE),
  (71,20,31,'TEXT','晚上七点，老地方',JSON_ARRAY(JSON_OBJECT('type','text','text','晚上七点，老地方')),@seed_time - INTERVAL 285 MINUTE),
  (72,21,37,'TEXT','[帖子]我想了下还是早点出发吧，真怕赶不上',JSON_ARRAY(JSON_OBJECT('type','post','postId',117),JSON_OBJECT('type','text','text','我想了下还是早点出发吧，真怕赶不上')),@seed_time - INTERVAL 109 MINUTE),
  (73,21,32,'TEXT','嗯嗯 我再问问别人',JSON_ARRAY(JSON_OBJECT('type','text','text','嗯嗯 我再问问别人')),@seed_time - INTERVAL 93 MINUTE),
  (74,22,42,'TEXT','[帖子]拼车还有空吗，我一个双肩包',JSON_ARRAY(JSON_OBJECT('type','post','postId',117),JSON_OBJECT('type','text','text','拼车还有空吗，我一个双肩包')),@seed_time - INTERVAL 81 MINUTE),
  (75,22,32,'TEXT','刚好最后一个，周六五点五十门口碰吧',JSON_ARRAY(JSON_OBJECT('type','text','text','刚好最后一个，周六五点五十门口碰吧')),@seed_time - INTERVAL 77 MINUTE),
  (76,22,42,'TEXT','好！我定三个闹钟',JSON_ARRAY(JSON_OBJECT('type','text','text','好！我定三个闹钟')),@seed_time - INTERVAL 63 MINUTE),
  (77,23,9,'TEXT','[帖子]借一天需要押金吗',JSON_ARRAY(JSON_OBJECT('type','post','postId',159),JSON_OBJECT('type','text','text','借一天需要押金吗')),@seed_time - INTERVAL 8191 MINUTE),
  (78,23,12,'TEXT','不用，到时候来登记下，轮子有点偏',JSON_ARRAY(JSON_OBJECT('type','text','text','不用，到时候来登记下，轮子有点偏')),@seed_time - INTERVAL 8150 MINUTE),
  (79,23,9,'TEXT','好的好的人在宿舍，十分钟到',JSON_ARRAY(JSON_OBJECT('type','text','text','好的好的人在宿舍，十分钟到')),@seed_time - INTERVAL 8075 MINUTE),
  (80,24,22,'TEXT','[帖子]所以最后差多少',JSON_ARRAY(JSON_OBJECT('type','post','postId',136),JSON_OBJECT('type','text','text','所以最后差多少')),@seed_time - INTERVAL 610 MINUTE),
  (81,24,17,'TEXT','不到一个点。我把那几个参数发你？',JSON_ARRAY(JSON_OBJECT('type','text','text','不到一个点。我把那几个参数发你？')),@seed_time - INTERVAL 598 MINUTE),
  (82,24,22,'TEXT','来，我看看我是不是也忘关了',JSON_ARRAY(JSON_OBJECT('type','text','text','来，我看看我是不是也忘关了')),@seed_time - INTERVAL 517 MINUTE),
  (83,25,14,'TEXT','[帖子]在四组团哪个门呀',JSON_ARRAY(JSON_OBJECT('type','post','postId',2),JSON_OBJECT('type','text','text','在四组团哪个门呀')),@seed_time - INTERVAL 208 MINUTE),
  (84,25,10,'TEXT','靠食堂那个，到了喊我',JSON_ARRAY(JSON_OBJECT('type','text','text','靠食堂那个，到了喊我')),@seed_time - INTERVAL 207 MINUTE),
  (85,25,14,'TEXT','到啦 灰帽子',JSON_ARRAY(JSON_OBJECT('type','text','text','到啦 灰帽子')),@seed_time - INTERVAL 192 MINUTE),
  (86,25,10,'TEXT','看到你了',JSON_ARRAY(JSON_OBJECT('type','text','text','看到你了')),@seed_time - INTERVAL 189 MINUTE),
  (87,26,17,'TEXT','[帖子]事务这一章我有份复习提纲，周末可以一起看',JSON_ARRAY(JSON_OBJECT('type','post','postId',149),JSON_OBJECT('type','text','text','事务这一章我有份复习提纲，周末可以一起看')),@seed_time - INTERVAL 3007 MINUTE),
  (88,26,2,'TEXT','周末要交报告 想这两天先过完',JSON_ARRAY(JSON_OBJECT('type','text','text','周末要交报告 想这两天先过完')),@seed_time - INTERVAL 2934 MINUTE),
  (89,26,17,'TEXT','[任务]我还是先点了申请，你要是找到更早的就选别人',JSON_ARRAY(JSON_OBJECT('type','task','taskId',125),JSON_OBJECT('type','text','text','我还是先点了申请，你要是找到更早的就选别人')),@seed_time - INTERVAL 2759 MINUTE),
  (90,26,2,'TEXT','约到梁帆了！谢谢你',JSON_ARRAY(JSON_OBJECT('type','text','text','约到梁帆了！谢谢你')),@seed_time - INTERVAL 2673 MINUTE),
  (91,26,17,'TEXT','ok，那我也可以安心睡懒觉了',JSON_ARRAY(JSON_OBJECT('type','text','text','ok，那我也可以安心睡懒觉了')),@seed_time - INTERVAL 2634 MINUTE),
  (92,27,27,'TEXT','[帖子]我可以提早去扮演一下迟到',JSON_ARRAY(JSON_OBJECT('type','post','postId',157),JSON_OBJECT('type','text','text','我可以提早去扮演一下迟到')),@seed_time - INTERVAL 6274 MINUTE),
  (93,27,5,'TEXT','哈哈哈好 你穿上次那件黄色卫衣就行',JSON_ARRAY(JSON_OBJECT('type','text','text','哈哈哈好 你穿上次那件黄色卫衣就行')),@seed_time - INTERVAL 6262 MINUTE),
  (94,27,27,'TEXT','行，我还带个包子',JSON_ARRAY(JSON_OBJECT('type','text','text','行，我还带个包子')),@seed_time - INTERVAL 6207 MINUTE),
  (95,28,6,'TEXT','[帖子]周日那场有多余的拍吗',JSON_ARRAY(JSON_OBJECT('type','post','postId',142),JSON_OBJECT('type','text','text','周日那场有多余的拍吗')),@seed_time - INTERVAL 1992 MINUTE),
  (96,28,43,'TEXT','能借到一把，拍柄有点细',JSON_ARRAY(JSON_OBJECT('type','text','text','能借到一把，拍柄有点细')),@seed_time - INTERVAL 1973 MINUTE),
  (97,28,6,'TEXT','没事我带手胶',JSON_ARRAY(JSON_OBJECT('type','text','text','没事我带手胶')),@seed_time - INTERVAL 1968 MINUTE),
  (98,29,8,'TEXT','[帖子]你是不是也坐二号线听到的',JSON_ARRAY(JSON_OBJECT('type','post','postId',137),JSON_OBJECT('type','text','text','你是不是也坐二号线听到的')),@seed_time - INTERVAL 1162 MINUTE),
  (99,29,41,'TEXT','对，到元通的时候',JSON_ARRAY(JSON_OBJECT('type','text','text','对，到元通的时候')),@seed_time - INTERVAL 1144 MINUTE),
  (100,29,8,'TEXT','我上次在学则路听到有人说家乡话，硬是跟人聊了两站',JSON_ARRAY(JSON_OBJECT('type','text','text','我上次在学则路听到有人说家乡话，硬是跟人聊了两站')),@seed_time - INTERVAL 1079 MINUTE),
  (101,1,2,'TEXT','[任务]选你了！在哪儿见？',JSON_ARRAY(JSON_OBJECT('type','task','taskId',125),JSON_OBJECT('type','text','text','选你了！在哪儿见？')),@seed_time - INTERVAL 2620 MINUTE),
  (102,1,3,'TEXT','杜厦三楼，坐电梯上来往左走',JSON_ARRAY(JSON_OBJECT('type','text','text','杜厦三楼，坐电梯上来往左走')),@seed_time - INTERVAL 2616 MINUTE),
  (103,1,2,'TEXT','我好像到另一头了，你出来接一下我😭',JSON_ARRAY(JSON_OBJECT('type','text','text','我好像到另一头了，你出来接一下我😭')),@seed_time - INTERVAL 1950 MINUTE),
  (104,1,3,'TEXT','你别动，我看到你了',JSON_ARRAY(JSON_OBJECT('type','text','text','你别动，我看到你了')),@seed_time - INTERVAL 1947 MINUTE),
  (105,1,3,'TEXT','[任务]刚把投屏的退回了，缺教室号。那两间投影型号不一样',JSON_ARRAY(JSON_OBJECT('type','task','taskId',128),JSON_OBJECT('type','text','text','刚把投屏的退回了，缺教室号。那两间投影型号不一样')),@seed_time - INTERVAL 478 MINUTE),
  (106,1,2,'TEXT','我记得是靠楼梯的，等下路过我再看一眼',JSON_ARRAY(JSON_OBJECT('type','text','text','我记得是靠楼梯的，等下路过我再看一眼')),@seed_time - INTERVAL 463 MINUTE),
  (107,1,3,'TEXT','[任务]刚那三本都拿到了吧，别忘了点个确认哈',JSON_ARRAY(JSON_OBJECT('type','task','taskId',10),JSON_OBJECT('type','text','text','刚那三本都拿到了吧，别忘了点个确认哈')),@seed_time - INTERVAL 2 HOUR),
  (108,1,3,'TEXT','如果是进门左手边那间就不用再跑了，我刚下课可以去核一下',JSON_ARRAY(JSON_OBJECT('type','text','text','如果是进门左手边那间就不用再跑了，我刚下课可以去核一下')),@seed_time - INTERVAL 28 MINUTE),
  (109,11,10,'TEXT','[帖子]箱子拉杆卡的时候按住中间那个钮再往下压一次就好了',JSON_ARRAY(JSON_OBJECT('type','post','postId',122),JSON_OBJECT('type','text','text','箱子拉杆卡的时候按住中间那个钮再往下压一次就好了')),@seed_time - INTERVAL 294 MINUTE),
  (110,11,2,'TEXT','好 我带两本书试下，晚饭前能到吗',JSON_ARRAY(JSON_OBJECT('type','text','text','好 我带两本书试下，晚饭前能到吗')),@seed_time - INTERVAL 290 MINUTE),
  (111,11,10,'TEXT','能，称一下重量再拿给你',JSON_ARRAY(JSON_OBJECT('type','text','text','能，称一下重量再拿给你')),@seed_time - INTERVAL 280 MINUTE),
  (112,7,33,'TEXT','[任务]卡里是两个文件，名字不一样，听一下 harmony 那个？',JSON_ARRAY(JSON_OBJECT('type','task','taskId',129),JSON_OBJECT('type','text','text','卡里是两个文件，名字不一样，听一下 harmony 那个？')),@seed_time - INTERVAL 122 MINUTE),
  (113,7,31,'TEXT','我这边听起来是同一个声音，可能导出的时候都没静音主唱。',JSON_ARRAY(JSON_OBJECT('type','text','text','我这边听起来是同一个声音，可能导出的时候都没静音主唱。')),@seed_time - INTERVAL 91 MINUTE),
  (114,7,33,'TEXT','我留着原工程，回去再听一次。',JSON_ARRAY(JSON_OBJECT('type','text','text','我留着原工程，回去再听一次。')),@seed_time - INTERVAL 75 MINUTE),
  (115,8,32,'TEXT','[帖子]手环插上没反应，你出之前还能正常充吗？',JSON_ARRAY(JSON_OBJECT('type','post','postId',145),JSON_OBJECT('type','text','text','手环插上没反应，你出之前还能正常充吗？')),@seed_time - INTERVAL 12 MINUTE),
  (116,8,34,'TEXT','可以的，你先试下我那根备用线，晚上带给你。',JSON_ARRAY(JSON_OBJECT('type','text','text','可以的，你先试下我那根备用线，晚上带给你。')),@seed_time - INTERVAL 8 MINUTE);

INSERT INTO conversations(id,user_a_id,user_b_id,created_at) VALUES
  (30,13,32,@seed_time - INTERVAL 3 MINUTE),
  (31,5,19,@seed_time - INTERVAL 13 MINUTE),
  (32,3,15,@seed_time - INTERVAL 7 MINUTE),
  (33,8,33,@seed_time - INTERVAL 62 MINUTE),
  (34,6,22,@seed_time - INTERVAL 22 MINUTE),
  (35,15,37,@seed_time - INTERVAL 141 MINUTE),
  (36,7,40,@seed_time - INTERVAL 90 MINUTE),
  (37,17,34,@seed_time - INTERVAL 24 MINUTE);

INSERT INTO messages(id,conversation_id,sender_id,type,preview,content,created_at) VALUES
  (117,30,13,'TEXT','[帖子]去年那个录屏我找到了',JSON_ARRAY(JSON_OBJECT('type','post','postId',161),JSON_OBJECT('type','text','text','去年那个录屏我找到了')),@seed_time - INTERVAL 3 MINUTE),
  (118,30,32,'TEXT','有网页版的嘛',JSON_ARRAY(JSON_OBJECT('type','text','text','有网页版的嘛')),@seed_time - INTERVAL 2 MINUTE),
  (119,30,13,'TEXT','网页早关了',JSON_ARRAY(JSON_OBJECT('type','text','text','网页早关了')),@seed_time - INTERVAL 2 MINUTE),
  (120,30,32,'TEXT','[任务]我们也在找电脑试，助教那边显示不全',JSON_ARRAY(JSON_OBJECT('type','task','taskId',130),JSON_OBJECT('type','text','text','我们也在找电脑试，助教那边显示不全')),@seed_time - INTERVAL 1 MINUTE),
  (121,31,5,'TEXT','[帖子]蜂鸟那篇今晚能给我不',JSON_ARRAY(JSON_OBJECT('type','post','postId',162),JSON_OBJECT('type','text','text','蜂鸟那篇今晚能给我不')),@seed_time - INTERVAL 13 MINUTE),
  (122,31,19,'TEXT','能 晚一点哈',JSON_ARRAY(JSON_OBJECT('type','text','text','能 晚一点哈')),@seed_time - INTERVAL 11 MINUTE),
  (123,31,5,'TEXT','明早十点之前都行',JSON_ARRAY(JSON_OBJECT('type','text','text','明早十点之前都行')),@seed_time - INTERVAL 9 MINUTE),
  (124,31,19,'TEXT','[任务]好 我再找个人看下',JSON_ARRAY(JSON_OBJECT('type','task','taskId',131),JSON_OBJECT('type','text','text','好 我再找个人看下')),@seed_time - INTERVAL 6 MINUTE),
  (125,32,3,'TEXT','[任务]教室有转接头吗',JSON_ARRAY(JSON_OBJECT('type','task','taskId',132),JSON_OBJECT('type','text','text','教室有转接头吗')),@seed_time - INTERVAL 7 MINUTE),
  (126,32,15,'TEXT','我带',JSON_ARRAY(JSON_OBJECT('type','text','text','我带')),@seed_time - INTERVAL 6 MINUTE),
  (127,32,3,'TEXT','需要我带转接头吗',JSON_ARRAY(JSON_OBJECT('type','text','text','需要我带转接头吗')),@seed_time - INTERVAL 5 MINUTE),
  (128,32,15,'TEXT','保险起见也带一下吧',JSON_ARRAY(JSON_OBJECT('type','text','text','保险起见也带一下吧')),@seed_time - INTERVAL 3 MINUTE),
  (129,33,8,'TEXT','[任务]是后面那个男声吗',JSON_ARRAY(JSON_OBJECT('type','task','taskId',133),JSON_OBJECT('type','text','text','是后面那个男声吗')),@seed_time - INTERVAL 62 MINUTE),
  (130,33,33,'TEXT','嗯嗯',JSON_ARRAY(JSON_OBJECT('type','text','text','嗯嗯')),@seed_time - INTERVAL 54 MINUTE),
  (131,33,8,'TEXT','前面有原片吗 感觉你这降噪开太大了',JSON_ARRAY(JSON_OBJECT('type','text','text','前面有原片吗 感觉你这降噪开太大了')),@seed_time - INTERVAL 49 MINUTE),
  (132,33,33,'TEXT','等下我给你传',JSON_ARRAY(JSON_OBJECT('type','text','text','等下我给你传')),@seed_time - INTERVAL 37 MINUTE),
  (133,34,6,'TEXT','[帖子]断在电机哪一头？',JSON_ARRAY(JSON_OBJECT('type','post','postId',169),JSON_OBJECT('type','text','text','断在电机哪一头？')),@seed_time - INTERVAL 22 MINUTE),
  (134,34,22,'TEXT','电机上的小铜片还在，线掉了',JSON_ARRAY(JSON_OBJECT('type','text','text','电机上的小铜片还在，线掉了')),@seed_time - INTERVAL 19 MINUTE),
  (135,34,6,'TEXT','[任务]我点申请了，明天中午北门见？',JSON_ARRAY(JSON_OBJECT('type','task','taskId',134),JSON_OBJECT('type','text','text','我点申请了，明天中午北门见？')),@seed_time - INTERVAL 11 MINUTE),
  (136,34,22,'TEXT','好 我十二点十分下课',JSON_ARRAY(JSON_OBJECT('type','text','text','好 我十二点十分下课')),@seed_time - INTERVAL 7 MINUTE),
  (137,35,37,'TEXT','[帖子]周三还读这篇吗',JSON_ARRAY(JSON_OBJECT('type','post','postId',171),JSON_OBJECT('type','text','text','周三还读这篇吗')),@seed_time - INTERVAL 141 MINUTE),
  (138,35,15,'TEXT','读 前半小时聊这个',JSON_ARRAY(JSON_OBJECT('type','text','text','读 前半小时聊这个')),@seed_time - INTERVAL 129 MINUTE),
  (139,35,37,'TEXT','有线上吗',JSON_ARRAY(JSON_OBJECT('type','text','text','有线上吗')),@seed_time - INTERVAL 115 MINUTE),
  (140,35,15,'TEXT','有 到时候发你会议号',JSON_ARRAY(JSON_OBJECT('type','text','text','有 到时候发你会议号')),@seed_time - INTERVAL 78 MINUTE),
  (141,36,40,'TEXT','[帖子]你们组也挑的鲨鱼吗',JSON_ARRAY(JSON_OBJECT('type','post','postId',165),JSON_OBJECT('type','text','text','你们组也挑的鲨鱼吗')),@seed_time - INTERVAL 90 MINUTE),
  (142,36,7,'TEXT','嗯嗯，周三讲 你们呢',JSON_ARRAY(JSON_OBJECT('type','text','text','嗯嗯，周三讲 你们呢')),@seed_time - INTERVAL 71 MINUTE),
  (143,36,40,'TEXT','周五，我们组换成别的了',JSON_ARRAY(JSON_OBJECT('type','text','text','周五，我们组换成别的了')),@seed_time - INTERVAL 53 MINUTE),
  (144,36,7,'TEXT','[任务]那还好 我们展板已经印了，生怕撞话题',JSON_ARRAY(JSON_OBJECT('type','task','taskId',138),JSON_OBJECT('type','text','text','那还好 我们展板已经印了，生怕撞话题')),@seed_time - INTERVAL 30 MINUTE),
  (145,37,34,'TEXT','[帖子]https://github.com/vanwayplus/open_solved_jepa 我跑的是这里面的默认配置',JSON_ARRAY(JSON_OBJECT('type','post','postId',164),JSON_OBJECT('type','text','text','https://github.com/vanwayplus/open_solved_jepa 我跑的是这里面的默认配置')),@seed_time - INTERVAL 24 MINUTE),
  (146,37,17,'TEXT','那咱俩跑的是同一个，官方和这个仓库分开的',JSON_ARRAY(JSON_OBJECT('type','text','text','那咱俩跑的是同一个，官方和这个仓库分开的')),@seed_time - INTERVAL 20 MINUTE),
  (147,37,34,'TEXT','你最后换到官方的了没',JSON_ARRAY(JSON_OBJECT('type','text','text','你最后换到官方的了没')),@seed_time - INTERVAL 11 MINUTE),
  (148,37,17,'TEXT','还没 先把组会讲完',JSON_ARRAY(JSON_OBJECT('type','text','text','还没 先把组会讲完')),@seed_time - INTERVAL 8 MINUTE);

INSERT INTO conversations(id,user_a_id,user_b_id,created_at) VALUES
  (38,13,22,@seed_time - INTERVAL 7 MINUTE),
  (39,17,31,@seed_time - INTERVAL 15 MINUTE),
  (40,11,40,@seed_time - INTERVAL 3 MINUTE);

INSERT INTO messages(id,conversation_id,sender_id,type,preview,content,created_at) VALUES
  (149,38,22,'TEXT','[帖子]原速我也没找到',JSON_ARRAY(JSON_OBJECT('type','post','postId',201),JSON_OBJECT('type','text','text','原速我也没找到')),@seed_time - INTERVAL 7 MINUTE),
  (150,38,13,'TEXT','没事没事 我明天先拍自己的',JSON_ARRAY(JSON_OBJECT('type','text','text','没事没事 我明天先拍自己的')),@seed_time - INTERVAL 6 MINUTE),
  (151,38,22,'TEXT','[任务]支架还要不 我有',JSON_ARRAY(JSON_OBJECT('type','task','taskId',141),JSON_OBJECT('type','text','text','支架还要不 我有')),@seed_time - INTERVAL 4 MINUTE),
  (152,38,13,'TEXT','要的！！',JSON_ARRAY(JSON_OBJECT('type','text','text','要的！！')),@seed_time - INTERVAL 2 MINUTE),
  (153,39,17,'TEXT','[任务]你排练还缺翻谱的吗',JSON_ARRAY(JSON_OBJECT('type','task','taskId',142),JSON_OBJECT('type','text','text','你排练还缺翻谱的吗')),@seed_time - INTERVAL 15 MINUTE),
  (154,39,31,'TEXT','缺！',JSON_ARRAY(JSON_OBJECT('type','text','text','缺！')),@seed_time - INTERVAL 12 MINUTE),
  (155,39,17,'TEXT','[任务]几点到呀',JSON_ARRAY(JSON_OBJECT('type','task','taskId',142),JSON_OBJECT('type','text','text','几点到呀')),@seed_time - INTERVAL 10 MINUTE),
  (156,39,31,'TEXT','下午三点 你方便吗',JSON_ARRAY(JSON_OBJECT('type','text','text','下午三点 你方便吗')),@seed_time - INTERVAL 7 MINUTE),
  (157,40,11,'TEXT','[帖子]是民诉吗 里面应该有两张订一起的卷子',JSON_ARRAY(JSON_OBJECT('type','post','postId',210),JSON_OBJECT('type','text','text','是民诉吗 里面应该有两张订一起的卷子')),@seed_time - INTERVAL 3 MINUTE),
  (158,40,40,'TEXT','对 我放一楼门卫那了',JSON_ARRAY(JSON_OBJECT('type','text','text','对 我放一楼门卫那了')),@seed_time - INTERVAL 2 MINUTE),
  (159,40,11,'TEXT','好好好太感谢了',JSON_ARRAY(JSON_OBJECT('type','text','text','好好好太感谢了')),@seed_time - INTERVAL 1 MINUTE);

UPDATE conversations c SET last_message_id=(SELECT MAX(m.id) FROM messages m WHERE m.conversation_id=c.id),
  last_message_at=(SELECT MAX(m.created_at) FROM messages m WHERE m.conversation_id=c.id);
INSERT INTO conversation_participants(conversation_id,user_id,last_read_message_id,last_read_at)
SELECT m.conversation_id,s.user_id,m.id,m.created_at
FROM (SELECT 2 AS user_id,107 AS message_id UNION ALL SELECT 3,108 UNION ALL SELECT 3,6 UNION ALL SELECT 4,5
      UNION ALL SELECT 2,8 UNION ALL SELECT 21,9 UNION ALL SELECT 3,53 UNION ALL SELECT 17,54) s
JOIN messages m ON m.id=s.message_id;

INSERT INTO conversation_participants(conversation_id,user_id,last_read_message_id,last_read_at) VALUES
  (5,2,14,@seed_time - INTERVAL 182 MINUTE),
  (5,9,15,@seed_time - INTERVAL 175 MINUTE),
  (6,3,19,@seed_time - INTERVAL 2109 MINUTE),
  (6,13,19,@seed_time - INTERVAL 2109 MINUTE),
  (7,31,113,@seed_time - INTERVAL 91 MINUTE),
  (7,33,114,@seed_time - INTERVAL 75 MINUTE),
  (8,32,115,@seed_time - INTERVAL 12 MINUTE),
  (8,34,116,@seed_time - INTERVAL 8 MINUTE),
  (9,9,30,@seed_time - INTERVAL 298 MINUTE),
  (9,13,30,@seed_time - INTERVAL 298 MINUTE),
  (10,2,32,@seed_time - INTERVAL 6 MINUTE),
  (10,5,33,@seed_time - INTERVAL 4 MINUTE),
  (11,2,110,@seed_time - INTERVAL 290 MINUTE),
  (11,10,111,@seed_time - INTERVAL 280 MINUTE),
  (12,2,39,@seed_time - INTERVAL 500 MINUTE),
  (12,12,39,@seed_time - INTERVAL 500 MINUTE),
  (13,6,41,@seed_time - INTERVAL 375 MINUTE),
  (13,15,41,@seed_time - INTERVAL 375 MINUTE),
  (14,2,43,@seed_time - INTERVAL 42 MINUTE),
  (14,25,44,@seed_time - INTERVAL 35 MINUTE),
  (15,2,49,@seed_time - INTERVAL 1575 MINUTE),
  (15,44,49,@seed_time - INTERVAL 1575 MINUTE);

INSERT INTO conversation_participants(conversation_id,user_id,last_read_message_id,last_read_at) VALUES
  (17,4,58,@seed_time - INTERVAL 32 MINUTE),
  (17,36,59,@seed_time - INTERVAL 19 MINUTE),
  (18,7,61,@seed_time - INTERVAL 31 MINUTE),
  (18,4,62,@seed_time - INTERVAL 20 MINUTE),
  (19,9,66,@seed_time - INTERVAL 71 MINUTE),
  (19,6,66,@seed_time - INTERVAL 71 MINUTE),
  (20,31,71,@seed_time - INTERVAL 285 MINUTE),
  (20,38,70,@seed_time - INTERVAL 371 MINUTE),
  (21,32,73,@seed_time - INTERVAL 93 MINUTE),
  (21,37,73,@seed_time - INTERVAL 93 MINUTE),
  (22,32,75,@seed_time - INTERVAL 77 MINUTE),
  (22,42,76,@seed_time - INTERVAL 63 MINUTE),
  (23,9,79,@seed_time - INTERVAL 8075 MINUTE),
  (23,12,79,@seed_time - INTERVAL 8075 MINUTE),
  (24,17,82,@seed_time - INTERVAL 517 MINUTE),
  (24,22,82,@seed_time - INTERVAL 517 MINUTE),
  (25,10,86,@seed_time - INTERVAL 189 MINUTE),
  (25,14,86,@seed_time - INTERVAL 189 MINUTE),
  (26,2,90,@seed_time - INTERVAL 2673 MINUTE),
  (26,17,91,@seed_time - INTERVAL 2634 MINUTE),
  (27,5,94,@seed_time - INTERVAL 6207 MINUTE),
  (27,27,94,@seed_time - INTERVAL 6207 MINUTE),
  (28,6,97,@seed_time - INTERVAL 1968 MINUTE),
  (28,43,97,@seed_time - INTERVAL 1968 MINUTE),
  (29,8,100,@seed_time - INTERVAL 1079 MINUTE),
  (29,41,100,@seed_time - INTERVAL 1079 MINUTE);

INSERT INTO conversation_participants(conversation_id,user_id,last_read_message_id,last_read_at) VALUES
  (30,13,119,@seed_time - INTERVAL 2 MINUTE),
  (30,32,120,@seed_time - INTERVAL 1 MINUTE),
  (31,5,124,@seed_time - INTERVAL 6 MINUTE),
  (31,19,124,@seed_time - INTERVAL 6 MINUTE),
  (32,3,127,@seed_time - INTERVAL 5 MINUTE),
  (32,15,128,@seed_time - INTERVAL 3 MINUTE),
  (33,8,132,@seed_time - INTERVAL 37 MINUTE),
  (33,33,132,@seed_time - INTERVAL 37 MINUTE),
  (34,6,135,@seed_time - INTERVAL 11 MINUTE),
  (34,22,136,@seed_time - INTERVAL 7 MINUTE),
  (35,15,140,@seed_time - INTERVAL 78 MINUTE),
  (35,37,140,@seed_time - INTERVAL 78 MINUTE),
  (36,7,144,@seed_time - INTERVAL 30 MINUTE),
  (36,40,143,@seed_time - INTERVAL 53 MINUTE),
  (37,17,148,@seed_time - INTERVAL 8 MINUTE),
  (37,34,148,@seed_time - INTERVAL 8 MINUTE);

INSERT INTO conversation_participants(conversation_id,user_id,last_read_message_id,last_read_at) VALUES
  (38,13,152,@seed_time - INTERVAL 2 MINUTE),
  (38,22,151,@seed_time - INTERVAL 4 MINUTE),
  (39,17,156,@seed_time - INTERVAL 7 MINUTE),
  (39,31,156,@seed_time - INTERVAL 7 MINUTE),
  (40,11,159,@seed_time - INTERVAL 1 MINUTE),
  (40,40,158,@seed_time - INTERVAL 2 MINUTE);

INSERT INTO user_blocks(blocker_id,blocked_id) VALUES(29,30),(2,44);

INSERT INTO moderation_decisions(id,target_type,target_id,handler_id,action,decision_note,target_user_id)
VALUES(1,'POST',1,1,'DISMISSED','作者在楼内说明了画图时的朝向，已置顶插座开关的位置。',2);
INSERT INTO reports(reporter_id,target_type,target_id,target_owner_id,reason,description,evidence_snapshot,
                    evidence_file_ids,status,moderation_decision_id,handled_at)
SELECT 5,'POST',p.id,p.author_id,'插座图画反了','从电梯出来靠窗那排应该在右边，担心会带错路。',
       JSON_OBJECT('title',p.title,'content',p.content,'tags',
                   (SELECT JSON_ARRAYAGG(tag) FROM post_tags WHERE post_id=p.id),'status',IF(p.comments_closed, 'CLOSED', p.status)),
       JSON_ARRAY(34),'DISMISSED',1,NOW()
FROM posts p WHERE p.id=1;
INSERT INTO reports(reporter_id,target_type,target_id,target_owner_id,reason,description,evidence_snapshot,
                    evidence_file_ids,status,moderation_decision_id,handled_at)
SELECT 2,'MESSAGE',m.id,m.sender_id,'反复推销','我明确拒绝了团购邀请，对方还在发广告。',
       JSON_OBJECT('conversationId',m.conversation_id,'targetMessageId',m.id,'targetContent',m.preview,'messages',
                   (SELECT JSON_ARRAYAGG(JSON_OBJECT('id',id,'senderId',sender_id,'type',type,'content',preview,
                          'parts',content,'fileId',file_id,'createdAt',DATE_FORMAT(created_at,'%Y-%m-%dT%H:%i:%s')))
                    FROM messages WHERE conversation_id=m.conversation_id)),
       JSON_ARRAY(),'PENDING',NULL,NULL
FROM messages m JOIN conversations c ON c.last_message_id=m.id WHERE c.id=15;

INSERT INTO moderation_decisions(id,target_type,target_id,handler_id,action,severity,decision_note,target_user_id,handled_at)
VALUES(2,'POST',155,1,'PUNISHED','MODERATE','该帖面向多个社团反复招揽印刷订单，已隐藏。',44,@seed_time - INTERVAL 78 HOUR);

INSERT INTO reports(reporter_id,target_type,target_id,target_owner_id,reason,description,evidence_snapshot,
                    evidence_file_ids,status,moderation_decision_id,created_at,handled_at)
SELECT r.reporter,'POST',p.id,p.author_id,r.reason,r.detail,JSON_OBJECT('title',p.title,'content',p.content,'tags',
       (SELECT JSON_ARRAYAGG(tag) FROM post_tags WHERE post_id=p.id),'status','PUBLISHED'),JSON_ARRAY(),
       IF(p.id=155,'PUNISHED','PENDING'),IF(p.id=155,2,NULL),@seed_time - INTERVAL r.age HOUR,IF(p.id=155,@seed_time - INTERVAL 78 HOUR,NULL)
FROM posts p JOIN (
    SELECT 155 post_id,12 reporter,'重复广告' reason,'刚在换书摊收到了相同的推销私信。' detail,82 age
    UNION ALL SELECT 152,31,'疑似商家引流','之前是卖挂绳，这次又在拉人印社刊。',17
    UNION ALL SELECT 152,33,'报价不透明','问了几次都让先报印量，担心还要额外收钱。',11
) r ON p.id=r.post_id;

INSERT INTO reports(reporter_id,target_type,target_id,target_owner_id,reason,description,evidence_snapshot,evidence_file_ids,created_at)
SELECT 38,'REPLY',r.id,r.author_id,'疑似推销','和之前团购帖的报价话术很像，请一起看看。',
       JSON_OBJECT('content',r.content,'postId',p.id,'postTitle',p.title),JSON_ARRAY(),@seed_time - INTERVAL 9 HOUR
FROM replies r JOIN posts p ON p.id=r.post_id WHERE r.id=290
UNION ALL
SELECT 23,'TASK',t.id,t.requester_id,'疑似代做','想确认是不是要直接帮忙完成课程作业。',
       JSON_OBJECT('taskId',t.id,'status',t.status,'title',t.title,'description',t.description,'campus',t.campus,
                   'location',t.location,'deliveryLocation',t.delivery_location,'completionStandard',t.completion_standard,
                   'rewardDescription',t.reward_description),JSON_ARRAY(),@seed_time - INTERVAL 3 MINUTE
FROM tasks t WHERE id=115
UNION ALL
SELECT 2,'USER',p.user_id,p.user_id,'反复推销','拒绝团购之后还在给我发报价，希望核对一下这个账号。',
       JSON_OBJECT('nickname',p.nickname,'bio',p.bio,'campus',p.campus,'college',p.college,
                   'interestTags',p.interest_tags,'skillTags',p.skill_tags),JSON_ARRAY(),@seed_time - INTERVAL 25 HOUR
FROM user_profiles p WHERE user_id=44;

INSERT INTO payment_orders(id,order_no,biz_type,biz_id,payer_id,payee_id,amount,status,created_at,settled_at,refunded_at)
SELECT id,CONCAT('DEMO-ESCROW-',id),'TASK_ESCROW',id,requester_id,IF(status='COMPLETED',provider_id,NULL),reward_amount,
       CASE WHEN status='COMPLETED' THEN 'SETTLED' WHEN status IN ('CANCELLED','REJECTED') THEN 'REFUNDED'
            ELSE 'FROZEN' END, created_at, completed_at,
       IF(status IN ('CANCELLED','REJECTED'),COALESCE(cancelled_at,updated_at),NULL)
FROM tasks WHERE reward_type='ONLINE';

DROP TEMPORARY TABLE IF EXISTS seed_ledger;
CREATE TEMPORARY TABLE seed_ledger (
  seq INT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT, order_id BIGINT, type VARCHAR(30), delta INT,
  frozen INT, occurred_at DATETIME, biz_type VARCHAR(50), biz_id BIGINT, remark VARCHAR(100)
);
INSERT INTO seed_ledger(user_id,type,delta,frozen,occurred_at,biz_type,biz_id,remark)
SELECT user_id,'INITIAL_VERIFICATION',100,0,reviewed_at,'VERIFICATION',id,'首次实名认证' FROM campus_verifications WHERE status='VERIFIED';
INSERT INTO point_check_ins(user_id,check_in_date,reward_amount,created_at)
SELECT u.id,DATE(@seed_time - INTERVAL d.days_ago DAY),5,
       IF(d.days_ago=0,DATE(@seed_time)+INTERVAL (TIME_TO_SEC(TIME(@seed_time))*MOD(u.id*17,97) DIV 100) SECOND,
          DATE(@seed_time - INTERVAL d.days_ago DAY) + INTERVAL (440+MOD(u.id*37+d.days_ago*83,736)) MINUTE)
FROM users u CROSS JOIN (SELECT 0 AS days_ago UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3
                         UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6) d
WHERE u.id IN (2,3,5,9,12,17,23,27,31,32,33,34,37,42) AND (u.id=32 OR MOD(u.id+d.days_ago,3)<>0)
  AND (d.days_ago>0 OR u.id IN (17,32,37));
INSERT INTO seed_ledger(user_id,type,delta,frozen,occurred_at,biz_type,remark)
SELECT user_id,'DAILY_CHECK_IN',reward_amount,0,created_at,'CHECK_IN',CONCAT('每日签到 ',check_in_date) FROM point_check_ins;
INSERT INTO seed_ledger(user_id,order_id,type,delta,frozen,occurred_at,biz_type,biz_id,remark)
SELECT payer_id,id,'ESCROW_FREEZE',-amount,amount,created_at,'TASK',biz_id,'任务冻结' FROM payment_orders ORDER BY id;
INSERT INTO seed_ledger(user_id,order_id,type,delta,frozen,occurred_at,biz_type,biz_id,remark)
SELECT payer_id,id,'ESCROW_REFUND',amount,-amount,refunded_at,'TASK',biz_id,'任务退款' FROM payment_orders WHERE status='REFUNDED';
INSERT INTO seed_ledger(user_id,order_id,type,delta,frozen,occurred_at,biz_type,biz_id,remark)
SELECT payer_id,id,'ESCROW_SETTLE',0,-amount,settled_at,'TASK',biz_id,'托管划出' FROM payment_orders WHERE status='SETTLED';
INSERT INTO seed_ledger(user_id,order_id,type,delta,frozen,occurred_at,biz_type,biz_id,remark)
SELECT payee_id,id,'ESCROW_SETTLE',amount,0,settled_at,'TASK',biz_id,'履约到账' FROM payment_orders WHERE status='SETTLED';
INSERT INTO point_transactions(user_id,payment_order_id,type,balance_delta,frozen_delta,balance_after,frozen_after,
                               biz_type,biz_id,remark,created_at)
SELECT user_id,order_id,type,delta,frozen,SUM(delta) OVER w,SUM(frozen) OVER w,biz_type,biz_id,remark,occurred_at
FROM seed_ledger WINDOW w AS (PARTITION BY user_id ORDER BY occurred_at,seq) ORDER BY occurred_at,seq;
INSERT INTO point_accounts(user_id,balance,frozen_balance)
SELECT u.id,COALESCE(SUM(t.balance_delta),0),COALESCE(SUM(t.frozen_delta),0)
FROM users u LEFT JOIN point_transactions t ON t.user_id=u.id GROUP BY u.id;

INSERT INTO notifications(receiver_id,type,title,content,related_type,related_id,actor_id,reply_id,read_at,created_at)
SELECT IFNULL(parent.author_id,p.author_id),'POST_REPLY',IF(parent.id IS NULL,'帖子收到新回复','你的回复收到新回复'),
       CONCAT('帖子“',p.title,'”：',r.content),'POST',p.id,r.author_id,r.id,
       IF(r.created_at < @seed_time - INTERVAL 24 HOUR,r.created_at + INTERVAL 1 HOUR,NULL),r.created_at
FROM replies r JOIN posts p ON p.id=r.post_id LEFT JOIN replies parent ON parent.id=r.parent_reply_id
WHERE r.author_id <> IFNULL(parent.author_id,p.author_id);
INSERT INTO notifications(receiver_id,type,title,content,related_type,related_id,actor_id,reply_id,created_at)
SELECT r.author_id,'REPLY_PINNED','回复已被置顶',p.title,'POST',p.id,p.author_id,r.id,r.created_at + INTERVAL 2 MINUTE
FROM posts p JOIN replies r ON r.id=p.pinned_reply_id WHERE r.author_id<>p.author_id;
INSERT INTO notifications(receiver_id,type,title,content,related_type,related_id,actor_id,read_at,created_at)
SELECT provider_id,'COMPLETION_CONFIRMED','任务已完成',f.title,'TASK',f.id,f.requester_id,
       @seed_time - INTERVAL 147 HOUR,f.completed_at FROM tasks f WHERE f.id=1
UNION ALL
SELECT 3,'REVIEW_RECEIVED','收到合作评价','对方给出了 5 星评价','TASK',1,2,
       @seed_time - INTERVAL 143 HOUR,@seed_time - INTERVAL 145 HOUR
UNION ALL
SELECT t.requester_id,'APPLICATION_CREATED','收到新的任务申请',t.title,'TASK',a.task_id,a.applicant_id,
       IF(a.id=3,@seed_time - INTERVAL 7 HOUR,a.handled_at),a.created_at
FROM task_applications a JOIN tasks t ON t.id=a.task_id WHERE a.status<>'WITHDRAWN'
UNION ALL
SELECT f.requester_id,'DIRECT_ACCEPTED','任务已确定接单者',f.title,'TASK',f.id,f.provider_id,NULL,f.accepted_at
FROM tasks f WHERE f.matching_mode='DIRECT_ACCEPT' AND f.provider_id IS NOT NULL
UNION ALL
SELECT f.requester_id,'PROOF_SUBMITTED','对方已提交完成说明，请验收',f.title,'TASK',f.id,f.provider_id,IF(f.id=2,f.updated_at,NULL),p.submitted_at
FROM tasks f JOIN completion_proofs p ON p.task_id=f.id WHERE f.id IN (2,10);
INSERT INTO notifications(receiver_id,type,title,content,related_type,related_id,actor_id,created_at,read_at)
SELECT followee_id,'USER_FOLLOWED','新增关注','有同学关注了你。','USER',follower_id,follower_id,created_at,IF(created_at<@seed_time - INTERVAL 1 DAY,created_at+INTERVAL 1 HOUR,NULL)
FROM user_follows;
UPDATE notifications SET proof_id=1 WHERE type='COMPLETION_CONFIRMED';
UPDATE notifications SET proof_id=IF(related_id=2,2,3) WHERE type='PROOF_SUBMITTED';
UPDATE notifications n JOIN task_applications a ON n.related_id=a.task_id AND n.actor_id=a.applicant_id
SET n.application_id=a.id WHERE n.type='APPLICATION_CREATED';
UPDATE notifications SET read_at=created_at + INTERVAL 30 MINUTE
WHERE read_at IS NULL AND type IN ('DIRECT_ACCEPTED','APPLICATION_CREATED') AND created_at<@seed_time - INTERVAL 24 HOUR;

INSERT INTO notifications(receiver_id,type,title,content,related_type,related_id,actor_id,proof_id,created_at,read_at)
SELECT t.requester_id,'PROOF_SUBMITTED','对方已提交完成说明，请验收',t.title,'TASK',t.id,t.provider_id,p.id,p.submitted_at,
       COALESCE(p.rejected_at,t.completed_at)
FROM completion_proofs p JOIN tasks t ON t.id=p.task_id WHERE p.id>=4
UNION ALL
SELECT t.provider_id,'COMPLETION_REJECTED','请修改后重新提交',p.reject_reason,'TASK',t.id,t.requester_id,p.id,p.rejected_at,
       IF(t.status='PENDING_CONFIRMATION',p.rejected_at+INTERVAL 1 HOUR,NULL)
FROM completion_proofs p JOIN tasks t ON t.id=p.task_id WHERE p.rejected_at IS NOT NULL
UNION ALL
SELECT t.provider_id,'COMPLETION_CONFIRMED','任务已完成',t.title,'TASK',t.id,t.requester_id,p.id,t.completed_at,
       t.completed_at+INTERVAL 1 HOUR
FROM completion_proofs p JOIN tasks t ON t.id=p.task_id
WHERE p.id>=4 AND t.status='COMPLETED' AND p.rejected_at IS NULL;

INSERT INTO notifications(receiver_id,type,title,content,related_type,related_id,actor_id,negotiation_id,created_at,read_at)
SELECT IF(n.initiator_id=t.requester_id,t.provider_id,t.requester_id),'NEGOTIATION_REQUESTED','对方申请取消任务',
       t.title,'TASK',t.id,n.initiator_id,n.id,n.created_at,n.handled_at
FROM task_negotiations n JOIN tasks t ON t.id=n.task_id
UNION ALL
SELECT IF(n.handler_id=t.requester_id,t.provider_id,t.requester_id),CONCAT('NEGOTIATION_',n.status),
       CASE n.status WHEN 'ACCEPTED' THEN '对方同意了你的申请，任务已取消'
          WHEN 'REJECTED' THEN '对方拒绝了你的取消申请' ELSE '对方撤回了取消申请' END,
       t.title,'TASK',t.id,n.handler_id,n.id,n.handled_at,n.handled_at+INTERVAL 20 MINUTE
FROM task_negotiations n JOIN tasks t ON t.id=n.task_id WHERE n.status IN ('ACCEPTED','REJECTED','WITHDRAWN');

INSERT INTO notifications(receiver_id,type,title,content,related_type,related_id,actor_id,created_at,read_at)
SELECT reviewee_id,'REVIEW_RECEIVED','收到合作评价',CONCAT('对方给出了 ',rating,' 星评价'),
       'TASK',task_id,reviewer_id,created_at,created_at+INTERVAL 1 HOUR FROM reviews WHERE id>1
UNION ALL
SELECT provider_id,'DELIVERY_EXTENDED','交付期限已延长',title,'TASK',id,requester_id,updated_at,NULL FROM tasks WHERE id=96
UNION ALL
SELECT requester_id,'OPEN_TIMEOUT_CANCELLED','招募到期，任务已取消',title,'TASK',id,NULL,cancelled_at,
       cancelled_at+INTERVAL 2 HOUR FROM tasks WHERE id=98;

INSERT INTO notifications(receiver_id,type,title,content,related_type,related_id,actor_id,application_id,created_at,read_at)
SELECT a.applicant_id,CONCAT('APPLICATION_',a.status),
       CASE a.status WHEN 'ACCEPTED' THEN '发布人已选定接单人' WHEN 'REJECTED' THEN '本次申请未被选中'
            ELSE '任务招募已变更，申请已取消' END,t.title,'TASK',t.id,IF(a.status='CANCELLED',NULL,t.requester_id),
       a.id,a.handled_at,a.handled_at+INTERVAL 15 MINUTE
FROM task_applications a JOIN tasks t ON t.id=a.task_id WHERE a.status IN ('ACCEPTED','REJECTED','CANCELLED');

INSERT INTO notifications(receiver_id,type,title,content,related_type,related_id,actor_id,created_at,read_at)
SELECT IF(d.initiator_id=t.requester_id,t.provider_id,t.requester_id),'DISPUTE_OPENED','对方申请了平台介入',
       t.title,'DISPUTE',d.id,d.initiator_id,d.created_at,d.handled_at
FROM task_disputes d JOIN tasks t ON t.id=d.task_id
UNION ALL
SELECT u.id,'DISPUTE_RESOLVED','平台已处理，任务已取消，报酬已退回发布人',t.title,'DISPUTE',d.id,NULL,
       d.handled_at,d.handled_at+INTERVAL 1 HOUR
FROM task_disputes d JOIN tasks t ON t.id=d.task_id JOIN users u ON u.id IN (t.provider_id,t.requester_id)
WHERE d.status='RESOLVED' AND t.status='CANCELLED' AND t.reward_type='ONLINE';

INSERT INTO notifications(receiver_id,type,title,content,related_type,related_id,created_at,read_at)
SELECT user_id,'VERIFICATION_REVIEWED','实名审核结果',COALESCE(reject_reason,'认证已通过'),'VERIFICATION',id,
       reviewed_at,IF(status='REJECTED',NULL,reviewed_at+INTERVAL 1 HOUR)
FROM campus_verifications WHERE reviewed_at IS NOT NULL AND user_id<>reviewer_id
UNION ALL
SELECT author_id,'CONTENT_REVIEWED','内容审核结果',IF(status='APPROVED','内容已通过审核',decision_note),
       target_type,target_id,handled_at,handled_at+INTERVAL 1 HOUR
FROM content_review_tickets WHERE status IN ('APPROVED','REJECTED')
UNION ALL
SELECT u.id,'REPORT_RESOLVED','举报处置结果',d.decision_note,'REPORT',r.id,d.handled_at,NULL
FROM reports r JOIN moderation_decisions d ON d.id=r.moderation_decision_id
JOIN users u ON u.id=r.reporter_id OR (d.action='PUNISHED' AND u.id=r.target_owner_id);

COMMIT;
