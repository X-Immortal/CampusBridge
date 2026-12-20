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
  (1, '平台管理员', '仙林', '软件学院', '轮值处理校园认证、帖子审核和履约争议。材料不齐时会把需要核对的房间号、时间或交接记录写进处理意见。', JSON_ARRAY('治理', '审核'), JSON_ARRAY('协调', '值班')),
  (2, '陈月', '仙林', '软件学院', '平时在图书馆三层写作业，周末给读书会做展签、摆旧书摊。找我交接书的话，午饭后西连廊最方便。', JSON_ARRAY('跑腿', '摄影'), JSON_ARRAY('前端', '文档')),
  (3, '梁帆', '仙林', '计算机学院', '电子社的工具箱暂时归我管。喜欢给旧电脑续命，骑车经过图书馆时也会帮忙捎一袋书。', JSON_ARRAY('技术', '二手'), JSON_ARRAY('Linux', '算法')),
  (4, '孙琪', '鼓楼', '商学院', '总在赶末班校车。最近和同学在收集鼓楼附近还在用的老招牌。', JSON_ARRAY('代办', '表格'), JSON_ARRAY('Excel', '沟通')),
  (5, '周婷', '仙林', '新闻传播学院', '校报摄影组，有时候为了等一道光错过晚饭。', JSON_ARRAY('活动', '写作'), JSON_ARRAY('摄影', '宣传')),
  (6, '王昊', '仙林', '物理学院', '物理楼和球场两头跑，投篮手感看天气。', JSON_ARRAY('快递', '实验'), JSON_ARRAY('搬运', '整理')),
  (7, '陆嘉', '鼓楼', '医学院', '在鼓楼实习。休息日最想做的事是睡到自然醒。', JSON_ARRAY('医疗', '跑腿'), JSON_ARRAY('耐心', '执行')),
  (8, '何霖', '仙林', '外国语学院', '喜欢看原声音乐剧，欢迎来交换歌单。', JSON_ARRAY('英语', '法语'), JSON_ARRAY('口语', '翻译')),
  (9, '高远', '仙林', '地理与海洋科学学院', '喜欢骑车，顺路任务接得多。', JSON_ARRAY('骑行', '地图'), JSON_ARRAY('跑腿', '导航')),
  (10, '彭欣', '仙林', '文学院', '收旧书，尤其是带前任主人批注的那种。', JSON_ARRAY('二手书', '课程'), JSON_ARRAY('整理', '答疑')),
  (11, '唐逸', '鼓楼', '法学院', '法援社值班中。闲下来会去踢半场。', JSON_ARRAY('办事', '咨询'), JSON_ARRAY('法条检索', '沟通')),
  (12, '徐云', '仙林', '环境学院', '旧物交换日常驻志愿者，负责每次收摊时找不到的那卷胶带。', JSON_ARRAY('社团', '公益'), JSON_ARRAY('组织', '提醒')),
  (13, '邵安', '仙林', '工程管理学院', '用剩下的木料做点小东西，爱拆也爱装。', JSON_ARRAY('工具', '维修'), JSON_ARRAY('焊接', '安装')),
  (14, '乔楠', '鼓楼', '历史学院', '喜欢旧地图和老照片，每周给家里写一张明信片。', JSON_ARRAY('讲座', '二手'), JSON_ARRAY('沟通', '记录')),
  (15, '杜哲', '仙林', '数学学院', '偶尔代班带习题课。也欢迎约球，网球新手。', JSON_ARRAY('数学', '答疑'), JSON_ARRAY('高数', '线代')),
  (16, '傅莹', '仙林', '化学化工学院', '喜欢把实验步骤画成小漫画。', JSON_ARRAY('实验', '代拿'), JSON_ARRAY('细致', '协作')),
  (17, '任可', '仙林', '人工智能学院', '写代码、练吉他，最近两件事都在卡进度。', JSON_ARRAY('脚本', 'Linux'), JSON_ARRAY('Python', '部署')),
  (18, '毛茂', '鼓楼', '社会学院', '在做社区口述史，录音笔常年随身。', JSON_ARRAY('问卷', '访谈'), JSON_ARRAY('采访', '整理')),
  (19, '叶欣', '仙林', '生命科学学院', '早起看鸟，晚上整理照片。刚学会分辨白头鹎和乌头翁。', JSON_ARRAY('早起', '实验'), JSON_ARRAY('守时', '细心')),
  (20, '林墨', '仙林', '哲学系', '看书很慢，听歌很杂。', JSON_ARRAY('讲座', '阅读'), JSON_ARRAY('记录', '交流')),
  (21, '宋然', '鼓楼', '建筑与城市规划学院', '住在模型室隔壁的那个人。', JSON_ARRAY('打印', '模型'), JSON_ARRAY('排版', '采购')),
  (22, '江楠', '仙林', '电子科学与工程学院', '喜欢折腾键盘，焊台可以借，记得还。', JSON_ARRAY('硬件', '元件'), JSON_ARRAY('焊接', '调试')),
  (23, '陶乐', '仙林', '教育研究院', '在自习室常坐靠过道那一排。', JSON_ARRAY('自习', '复习'), JSON_ARRAY('组织', '提醒')),
  (24, '顾雯', '鼓楼', '国际关系学院', '喜欢烘焙和逛花市。', JSON_ARRAY('国际生', '咨询'), JSON_ARRAY('英文邮件', '沟通')),
  (25, '陆宸', '仙林', '天文与空间科学学院', '天文社，白天补觉，晚上看云。', JSON_ARRAY('夜跑', '急单'), JSON_ARRAY('守时', '搬运')),
  (26, '谢雨', '仙林', '管理学院', '带着相机跑步，跑两步拍一张。', JSON_ARRAY('资料', '代办'), JSON_ARRAY('表格', '归档')),
  (27, '依然', '仙林', '软件学院', '刚注册，资料已提交审核。', JSON_ARRAY('新生', '问路'), JSON_ARRAY('沟通', '记录')),
  (28, '蔡溪', '鼓楼', '商学院', '准备开始接一些小任务。', JSON_ARRAY('表格', '学习'), JSON_ARRAY('整理', '执行')),
  (29, '齐木', '仙林', '信息管理学院', '刚来平台，先看看帖子。', JSON_ARRAY('二手', '咨询'), JSON_ARRAY('检索', '写作')),
  (30, '安然', '鼓楼', '文学院', '平时潜水，偶尔回帖。', JSON_ARRAY('讲座', '书单'), JSON_ARRAY('校对', '记录'));

INSERT INTO user_profiles(user_id,nickname,campus,college,bio,interest_tags,skill_tags) VALUES
  (31,'江知夏','浦口','艺术学院','把排练室的旧唱片挨个听一遍。',JSON_ARRAY('黑胶','乐队'),JSON_ARRAY('贝斯','录音')),
  (32,'徐畅','苏州','智能科学与技术学院','喜欢跑步，刚刚熬过第一个十公里。',JSON_ARRAY('夜跑','桌游'),JSON_ARRAY('Python','配速')),
  (33,'程小满','浦口','传媒学院','爱做饭也爱拍照，最近在攒一本宿舍食谱。',JSON_ARRAY('美食','摄影'),JSON_ARRAY('烘焙','修图')),
  (34,'林野','苏州','集成电路学院','周末在创客空间，平时出没在球场。',JSON_ARRAY('球类','手工'),JSON_ARRAY('焊接','木工')),
  (35,'林林不迟到','仙林','文学院','猫毛过敏的云养猫选手。',JSON_ARRAY('猫','推理'),JSON_ARRAY()),
  (36,'陈小希','鼓楼','建筑学院','常年缺切割垫。',JSON_ARRAY('模型'),JSON_ARRAY('素描')),
  (37,'陈然','苏州','数学学院','',JSON_ARRAY('音乐'),JSON_ARRAY()),
  (38,'高禾','浦口','艺术学院','学琴两年半，还在练基本功。',JSON_ARRAY('钢琴'),JSON_ARRAY('视唱')),
  (39,'小鱼干','仙林','生命科学学院','今天在湖边看到了翠鸟！',JSON_ARRAY('观鸟','徒步'),JSON_ARRAY('剪辑')),
  (40,'陆小路','鼓楼','医学院','',JSON_ARRAY('骑行'),JSON_ARRAY()),
  (41,'江晚','仙林','外国语学院','在看没有字幕的电影。',JSON_ARRAY('电影','法语'),JSON_ARRAY('翻译')),
  (42,'月亮打烊了','苏州','软件学院','咖啡因减量中。',JSON_ARRAY('咖啡'),JSON_ARRAY('手冲')),
  (43,'风穿过看台','仙林','教育学院','',JSON_ARRAY('足球'),JSON_ARRAY()),
  (44,'叶子','浦口','传媒学院','收集旧杂志和各地的车票。',JSON_ARRAY('拼贴'),JSON_ARRAY('排版'));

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
  (29,2,'POST','demo/clinic-lobby-sketch.png','clinic-lobby-sketch.png','image/png',30216),
  (30,3,'COMPLETION_PROOF','demo/exhibit-handoff-list.png','exhibit-handoff-list.png','image/png',46548),
  (31,3,'DISPUTE_EVIDENCE','demo/classroom-request-copy.png','classroom-request-copy.png','image/png',44575),
  (32,3,'MESSAGE','demo/exhibit-delivery-slip.png','exhibit-delivery-slip.png','image/png',41639),
  (33,9,'POST','demo/east-gate-detour.png','east-gate-detour.png','image/png',31920),
  (34,2,'POST','demo/library-outlets.png','library-outlets.png','image/png',29867),
  (35,26,'POST','demo/swap-price-cards.png','swap-price-cards.png','image/png',38520);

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
  (73,10,'POST','demo/pexels-1058277.jpg','pexels-1058277.jpg','image/jpeg',138448,@seed_time - INTERVAL 344 MINUTE),
  (74,12,'POST','demo/pexels-1370295.jpg','pexels-1370295.jpg','image/jpeg',175226,@seed_time - INTERVAL 509 MINUTE),
  (75,12,'POST','demo/pexels-256455.jpg','pexels-256455.jpg','image/jpeg',162861,@seed_time - INTERVAL 509 MINUTE),
  (76,12,'POST','demo/pexels-2908984.jpg','pexels-2908984.jpg','image/jpeg',121438,@seed_time - INTERVAL 509 MINUTE),
  (77,12,'POST','demo/pexels-3747468.jpg','pexels-3747468.jpg','image/jpeg',83472,@seed_time - INTERVAL 509 MINUTE),
  (78,9,'POST','demo/pexels-100582.jpg','pexels-100582.jpg','image/jpeg',165914,@seed_time - INTERVAL 675 MINUTE),
  (79,23,'POST','demo/pexels-414645.jpg','pexels-414645.jpg','image/jpeg',107999,@seed_time - INTERVAL 919 MINUTE),
  (80,23,'POST','demo/pexels-302899.jpg','pexels-302899.jpg','image/jpeg',41020,@seed_time - INTERVAL 919 MINUTE),
  (81,31,'POST','demo/pexels-164860.jpg','pexels-164860.jpg','image/jpeg',62869,@seed_time - INTERVAL 1178 MINUTE),
  (82,22,'POST','demo/pexels-164938.jpg','pexels-164938.jpg','image/jpeg',91252,@seed_time - INTERVAL 1434 MINUTE),
  (83,3,'POST','demo/pexels-2582937.jpg','pexels-2582937.jpg','image/jpeg',203928,@seed_time - INTERVAL 1702 MINUTE),
  (84,8,'POST','demo/pexels-1587927.jpg','pexels-1587927.jpg','image/jpeg',31502,@seed_time - INTERVAL 2052 MINUTE),
  (85,17,'POST','demo/pexels-270360.jpg','pexels-270360.jpg','image/jpeg',79710,@seed_time - INTERVAL 2459 MINUTE),
  (86,34,'POST','demo/pexels-4219654.jpg','pexels-4219654.jpg','image/jpeg',146871,@seed_time - INTERVAL 2738 MINUTE),
  (87,15,'POST','demo/pexels-209977.jpg','pexels-209977.jpg','image/jpeg',174703,@seed_time - INTERVAL 2967 MINUTE),
  (88,14,'POST','demo/pexels-590493.jpg','pexels-590493.jpg','image/jpeg',91203,@seed_time - INTERVAL 3645 MINUTE),
  (89,19,'POST','demo/pexels-1643457.jpg','pexels-1643457.jpg','image/jpeg',103126,@seed_time - INTERVAL 4176 MINUTE),
  (90,24,'POST','demo/pexels-931177.jpg','pexels-931177.jpg','image/jpeg',309482,@seed_time - INTERVAL 4799 MINUTE),
  (91,24,'POST','demo/pexels-3910065.jpg','pexels-3910065.jpg','image/jpeg',117779,@seed_time - INTERVAL 4799 MINUTE),
  (92,7,'POST','demo/pexels-955137.jpg','pexels-955137.jpg','image/jpeg',60758,@seed_time - INTERVAL 5294 MINUTE),
  (93,26,'POST','demo/pexels-459225.jpg','pexels-459225.jpg','image/jpeg',70377,@seed_time - INTERVAL 6023 MINUTE),
  (94,26,'POST','demo/pexels-2217365.jpg','pexels-2217365.jpg','image/jpeg',401903,@seed_time - INTERVAL 6023 MINUTE),
  (95,26,'POST','demo/pexels-1064162.jpg','pexels-1064162.jpg','image/jpeg',128823,@seed_time - INTERVAL 6023 MINUTE),
  (96,20,'POST','demo/pexels-207740.jpg','pexels-207740.jpg','image/jpeg',142692,@seed_time - INTERVAL 6611 MINUTE),
  (97,13,'POST','demo/pexels-698808.jpg','pexels-698808.jpg','image/jpeg',36713,@seed_time - INTERVAL 7691 MINUTE),
  (98,18,'POST','demo/pexels-4144221.jpg','pexels-4144221.jpg','image/jpeg',96034,@seed_time - INTERVAL 8318 MINUTE),
  (99,32,'POST','demo/pexels-2526878.jpg','pexels-2526878.jpg','image/jpeg',103544,@seed_time - INTERVAL 9452 MINUTE),
  (100,37,'POST','demo/pexels-3165335.jpg','pexels-3165335.jpg','image/jpeg',136081,@seed_time - INTERVAL 10423 MINUTE),
  (101,33,'POST','demo/pexels-2092906.jpg','pexels-2092906.jpg','image/jpeg',200850,@seed_time - INTERVAL 11850 MINUTE),
  (102,6,'POST','demo/pexels-841130.jpg','pexels-841130.jpg','image/jpeg',119356,@seed_time - INTERVAL 12372 MINUTE),
  (103,36,'POST','demo/pexels-207691.jpg','pexels-207691.jpg','image/jpeg',133072,@seed_time - INTERVAL 13985 MINUTE),
  (104,11,'POST','demo/pexels-258395.jpg','pexels-258395.jpg','image/jpeg',81508,@seed_time - INTERVAL 15401 MINUTE),
  (105,14,'POST','demo/pexels-207924.jpg','pexels-207924.jpg','image/jpeg',96630,@seed_time - INTERVAL 16711 MINUTE),
  (106,25,'POST','demo/pexels-776117.jpg','pexels-776117.jpg','image/jpeg',40933,@seed_time - INTERVAL 18123 MINUTE),
  (107,42,'POST','demo/pexels-324028.jpg','pexels-324028.jpg','image/jpeg',65649,@seed_time - INTERVAL 19327 MINUTE),
  (108,5,'POST','demo/pexels-110501.jpg','pexels-110501.jpg','image/jpeg',48083,@seed_time - INTERVAL 21531 MINUTE),
  (109,35,'POST','demo/pexels-248280.jpg','pexels-248280.jpg','image/jpeg',65216,@seed_time - INTERVAL 22801 MINUTE),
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

UPDATE campus_verifications SET created_at=IF(status='PENDING',@seed_time - INTERVAL user_id HOUR,@seed_time - INTERVAL 30 DAY);
UPDATE user_profiles p JOIN users u ON u.id=p.user_id SET p.created_at=u.created_at,p.updated_at=u.created_at;
UPDATE files SET created_at=@seed_time - INTERVAL 30 DAY WHERE purpose='VERIFICATION';

INSERT INTO posts(id, author_id, title, content, status, comments_closed, created_at, updated_at) VALUES
  (1, 2, '校医院西门的取号机搬到哪儿了？', '上次陪室友去还是进门靠右，这次走西门只看见一排取药窗口。手里有预约单，想少绕一点路。附了我画的大厅草图，去过的同学能帮忙指一下吗？', 'PUBLISHED', TRUE, @seed_time - INTERVAL 196 HOUR, @seed_time - INTERVAL 196 HOUR);
INSERT INTO posts(id, author_id, title, content, status, created_at, updated_at) VALUES
  (2, 10, '出一本摊得很平的《现代汉语》，介意笔记的先看描述', '上册的语音部分用铅笔做过标调，下册基本空白。两本合起来十二块，想留给下学期真的要上这门课的人。午饭后我会在四组团门口坐一会儿，可以先翻再决定。', 'PUBLISHED', @seed_time - INTERVAL 8 HOUR, @seed_time - INTERVAL 8 HOUR),
  (3, 17, '数模队里缺一个愿意追问数据从哪来的人', '我和队友拿食堂排队做了个小题，模型跑出来说只开一个窗口最快，查了半天才发现漏记了离队的人。想再找一位一起做现场观察，每周抽一顿饭碰头，第一次只带纸笔就行。

我们现在的记录纸上有「到窗口」「拿餐」两列。第一天我站在队尾，队友站在窗口，回来一对发现两个人记的根本不是同一拨人。下次想先用十分钟统一怎么记，再各看一个窗口。你要是对建模没经验也没关系，会问一句“刚才那个人去哪儿了”就很有帮助。', 'PUBLISHED', @seed_time - INTERVAL 26 HOUR, @seed_time - INTERVAL 26 HOUR),
  (4, 12, '旧书交换日的志愿者签到桌放哪边合适', '上回签到队伍挡住了借阅口。这次想把桌子移到连廊入口，轮班的同学可直接去找绿布桌牌。有没有推过书车的朋友，能帮我看看这个位置转弯够不够宽？', 'PENDING_REVIEW', @seed_time - INTERVAL 6 HOUR, @seed_time - INTERVAL 6 HOUR),
  (5, 21, 'A3 描图纸别急着裁，鼓楼这台扫描仪能吃整张', '做城市街角测绘时试了两种压法。用一张白卡纸垫背，铅笔线比直接盖盖板清楚很多。想问同样画针管笔的同学，细线导出灰度后发虚，有没有保留线宽的设置？', 'PUBLISHED', @seed_time - INTERVAL 15 HOUR, @seed_time - INTERVAL 15 HOUR),
  (6, 5, '借一块反光板，给话剧社的节目单补两张定妆照', '排练厅北窗下午有光，黑衣服那一侧容易糊成一团。五合一里面的白面就够，直径六十厘米最好。我带夹子，拍完会现场折好还给你；愿意一起试光也欢迎。', 'PUBLISHED', @seed_time - INTERVAL 11 HOUR, @seed_time - INTERVAL 11 HOUR),
  (7, 19, '清晨从羊山湖回学校，有人愿意一起记鸟吗', '最近三次都在木桥边听到同一种叫声，翻图鉴越翻越不确定。想找一两位慢慢走，只认常见种，不赶打卡点。带望远镜的可以轮着看，我会带记录板。', 'PUBLISHED', @seed_time - INTERVAL 20 HOUR, @seed_time - INTERVAL 20 HOUR),
  (8, 8, '捡到一枚写着「海盐」的吉他拨片', '是在食堂二楼靠窗的桌脚边捡到的，另一面还有手写的小图案。可能不贵但像是自己做的。失主私信说一下背面的图案，我这两天午饭都在二楼。', 'PUBLISHED', @seed_time - INTERVAL 37 HOUR, @seed_time - INTERVAL 37 HOUR),
  (9, 15, '线代里那个“看起来没动”的方向，有谁想一起画一遍', '给室友讲特征向量时发现光写式子很绕。我把一个方格拉成平行四边形，留着没画箭头，想找人一起试讲十分钟。欢迎说自己在哪一步看不懂。', 'PUBLISHED', @seed_time - INTERVAL 19 HOUR, @seed_time - INTERVAL 19 HOUR),
  (10, 9, '骑车去东门，雨后别走球场后面那段砖道', '昨天前轮在弯里滑了一下，主要是排水口旁那三四块砖积了泥。我绕到看台另一侧才发现也就多一小段。把两个岔口画在图上了，第一次去的同学可以存一下。

从东门进来，看到南看台先别抄近路穿球场。沿看台外墙走，到饮水台再拐，两个岔口都能看见路灯。我在图上把积泥那段涂成了橙色。

回程方向刚好反过来，所以我没在图上写“向左”。如果你是推车或者推行李箱过的，想听听外侧那条路上有没有我骑车时没留意的坎。', 'PUBLISHED', @seed_time - INTERVAL 2 HOUR, @seed_time - INTERVAL 2 HOUR),
  (11, 2, '把三层书架之间的插座画出来了，求补漏', '带电脑去图书馆三层，经常坐下才发现桌底只有网口。我按座位排画了一版简图，蓝点是亲自试过有电的，空白处还没试。靠楼梯那一排最近有人用过吗？

图是按坐在楼梯口往里看的方向画的。我原来用叉号标没测的位子，室友一眼看过去以为是坏的，所以改成只画蓝点。桌下一排三个孔算一个位置，有没有电我是用台灯试的。

如果要补，麻烦说“哪一排、从过道数第几张桌”就行。暂时别报座位号，周末移动过桌子后那个编号已经对不太上了。', 'PUBLISHED', @seed_time - INTERVAL 4 HOUR, @seed_time - INTERVAL 4 HOUR),
  (12, 14, '老照片背面的“南园”是现在的哪个门？', '整理校史展征集来的照片，背面铅笔写着南园篮球赛。看台还在，门房的方向和我记得的不太一样。想听听在鼓楼参加过院赛的同学怎么辨认，核实了再写进展签。

有个小细节：照片左下角露出一截自行车棚，门柱外侧贴着一张横告示。我们翻过两本纪念册，只有一张能看见车棚，拍摄方向却相反。如果你手边恰好有类似角度的老照片，描述一下球场和车棚的位置关系就好，不用把家里相册扫描上传。', 'PUBLISHED', @seed_time - INTERVAL 54 HOUR, @seed_time - INTERVAL 54 HOUR),
  (13, 3, '有人给旧笔记本换过键帽吗，想借个同款比一下卡扣', '我的方向键能按但回弹歪了，拆下来才看到剪刀脚有两个版本。先不想买整套，想找同款键盘对一下底部形状。下午在计科楼一楼，只看不拆你的。', 'PUBLISHED', @seed_time - INTERVAL 9 HOUR, @seed_time - INTERVAL 9 HOUR),
  (14, 7, '想给校医院导诊台做一份大字版楼层卡', '值班时遇到好几位家长把检验和检查的窗口看混。我试排了一张黑白版，用箭头代替了颜色，想请不熟悉楼层的同学试走一次，告诉我在哪个转角会犹豫。', 'PUBLISHED', @seed_time - INTERVAL 62 HOUR, @seed_time - INTERVAL 62 HOUR),
  (15, 23, '期末自习小组还空一个座，不要求全天在线', '我们每次只约两个四十分钟，中间去打水，结束时互相讲一道还没搞懂的题。有人晚到也不用补时。喜欢安静、但一个人容易摸手机的话，可以先来试一晚。

现在三个人，学的课完全不一样。我发现这样反倒不容易抄对方的解法，听的人只负责问“这一步怎么来的”。第一轮结束去不去打水随意，不查手机也不排座位。来之前说你大概几点走，我们就按最早要走的那个人安排最后一轮。', 'PUBLISHED', @seed_time - INTERVAL 31 HOUR, @seed_time - INTERVAL 31 HOUR),
  (16, 22, '借出的杜邦线回来了，多了一根特别短的黄线', '周三在电子实验室拼板的几组同学，有人少了一根两头母口的短线吗？我的袋子里只有这根颜色不对。实验箱先留在公共柜，我下次去会带上它。', 'PUBLISHED', @seed_time - INTERVAL 82 HOUR, @seed_time - INTERVAL 82 HOUR),
  (17, 18, '请坐过末班校车的同学试读两道访谈题', '做通勤调查，我们第一版直接问“等多久算太久”，收到的全是一个数字。想改成讲一段最近的经历。五分钟就好，不录音，不收姓名，读着像考试题也请直说。', 'PUBLISHED', @seed_time - INTERVAL 13 HOUR, @seed_time - INTERVAL 13 HOUR),
  (18, 16, '护目镜怎么和近视眼镜一起收，镜片才不会蹭花？', '实验课发的硬盒只能塞一副，我把护目镜套在外面放书包，走到宿舍就磨出一条印。想找能挂在包外面的小袋子，有人用过不容易积灰的款式吗？', 'PUBLISHED', @seed_time - INTERVAL 88 HOUR, @seed_time - INTERVAL 88 HOUR),
  (19, 11, '社团章程里的投票例子，用“弃权”还是“未投票”好理解', '今晚要给新干事讲换届流程。我拿五个人开会举例，其中一个提前离场；按现在的图看不出他和举手弃权的区别。想请当过记录员的同学帮我看看怎么写更清楚。', 'PUBLISHED', @seed_time - INTERVAL 45 HOUR, @seed_time - INTERVAL 45 HOUR),
  (20, 24, '给交换生的食堂点餐卡，还缺几句窗口真的会问的话', '目前收了“打包还是堂食”“饭多一点吗”，试着念给同学听才发现“刷这边”也容易听错。如果你在窗口被哪一句难住过，可以把原话留在楼里，我会补上拼音。

已经试过的卡片，正面写窗口听到的一句话，背面写你可以怎么回答。比如“要辣吗”后面留两个选项，“微辣”和“一点都不要”。我原来把“这边付”翻成要去另一个窗口，真有人端着盘子走了，所以这句特别想听食堂里最自然的版本。', 'PUBLISHED', @seed_time - INTERVAL 23 HOUR, @seed_time - INTERVAL 23 HOUR),
  (21, 6, '出一辆只能挂左侧的后货架车筐，先量尺寸', '车筐用了一个学期，卡扣宽度固定，右边挂会碰到变速线。我用尺子量过，上沿二十八厘米，能放一袋实验服。想要的话把车推到车棚，装得稳再带走。', 'PUBLISHED', @seed_time - INTERVAL 5 HOUR, @seed_time - INTERVAL 5 HOUR),
  (22, 20, '小放映室看完片后留十分钟聊声音，有人来吗', '这次选的是没有对白的短片。第一次只看，第二次背对屏幕听，想试试大家记住的是不是同一个场景。不需要提前看材料，椅子只有八把，回帖我给你留一把。', 'PUBLISHED', @seed_time - INTERVAL 71 HOUR, @seed_time - INTERVAL 71 HOUR),
  (23, 25, '想拍月亮从天线边缘出来，该站哪一级台阶？', '昨晚在田径场南看台试了三个位置，焦段够了，可月亮总被顶棚挡住。准备再早到一会儿，带三脚架的同学愿意一起踩点吗？我可以共享快门线。', 'PUBLISHED', @seed_time - INTERVAL 7 HOUR, @seed_time - INTERVAL 7 HOUR),
  (24, 13, '修伞摊今天收到了三种不同的伞骨，先分清再来换', '同一把折叠伞，靠手柄和靠伞尖的杆子长度也不同。带整把来比最方便，实在带不了就拍一下两个铆钉之间的尺子。工具箱在工程楼门口，不用买配件再来。', 'PUBLISHED', @seed_time - INTERVAL 108 HOUR, @seed_time - INTERVAL 108 HOUR),
  (25, 4, '鼓楼到仙林的校车上丢了一个装票据的蓝夹子', '最外面是一张空白报销封面，不含银行卡。下车时坐在中门后排靠过道的位置，已经去失物处登记。捡到的话请直接交司机，留一句车次就好。', 'PUBLISHED', @seed_time - INTERVAL 35 HOUR, @seed_time - INTERVAL 35 HOUR),
  (26, 26, '给跳蚤市场摊主的零钱袋，装多少面额最顺手？', '我们第一次当收银，标价大多是三块五块。上届留下了一个双层袋子，我想一边找零一边放整钱。有摆过摊的同学愿意分享半天大概需要换多少零钱吗？', 'PUBLISHED', @seed_time - INTERVAL 28 HOUR, @seed_time - INTERVAL 28 HOUR),
  (27, 10, '读书会换书单，想听一本读到一半舍不得还的书', '上次大家都带了书名，这次想换个办法：挑一页你舍不得跳过的，读两段再决定要不要借。文学和科普都行，不用准备读后感。我先带一本写桥梁工匠的口述史。', 'PUBLISHED', @seed_time - INTERVAL 73 HOUR, @seed_time - INTERVAL 73 HOUR),
  (28, 2, '相机里有一张辩论赛结束后的合照，找当天散场的四辩', '收拾存储卡才发现最后一张是两队在讲台旁边互相鞠躬。台下太暗，认不全人，我也不打算直接发大图。认识其中一队的请私信告诉我辩题，我把原片传过去。', 'PUBLISHED', @seed_time - INTERVAL 57 HOUR, @seed_time - INTERVAL 57 HOUR),
  (29, 3, '分享一块旧显示器当竖屏的教训：支架底盘比想象中宽', '在宿舍把二十四寸屏转过来后，底盘正好压住了抽屉。垫高会晃，最后是把主屏挪到桌角才放得下。有人用桌夹支架吗？想知道桌沿那层挡板要留多宽。', 'PUBLISHED', @seed_time - INTERVAL 146 HOUR, @seed_time - INTERVAL 146 HOUR),
  (30, 12, '旧书交换日收书范围，习题册写过几页可以拿来吗？', '收到好几条私信问这个。我们最关心的是下一位同学能不能继续用，例题上有笔记没关系，整本填满答案就适合拆作草稿。你拿不准的那本，可以描述一下前几章的情况。

几种常被问到的情况：附赠的答案册丢了，写在便签上就可以；上下册只剩一本，别绑成一套，按单本摆；有姓名的扉页可以自己遮住。摊位只有两张桌子，大部头词典最好先告诉我尺寸，我好把重的留在靠墙那边。', 'PUBLISHED', @seed_time - INTERVAL 27 HOUR, @seed_time - INTERVAL 27 HOUR),
  (31, 8, '午休法语角想试试“丢了一只手套”这道情景题', '前两次大家介绍完自己就冷场。这次两人一组，一个在失物处值班，一个来描述手套，五分钟后互换。刚学颜色和方位也能参加，我会把生词写在卡片背面。', 'PUBLISHED', @seed_time - INTERVAL 18 HOUR, @seed_time - INTERVAL 18 HOUR),
  (32, 5, '节目单印样上的黑底发灰，是导出还是纸的问题？', '屏幕上两块黑几乎一样，打印出来照片边缘却有个灰框。文件是排版软件导出的 PDF，用的是社团一直买的哑粉纸。有没有印过大面积深色的同学愿意带一张样张来对一下？', 'PUBLISHED', @seed_time - INTERVAL 77 HOUR, @seed_time - INTERVAL 77 HOUR),
  (33, 9, '拼一套自行车补胎片，我只用圆形小片', '我的工具盒还缺两片小圆贴，一整包用不完又怕胶水干了。想找在仙林骑通勤车的同学平分，或者你有闲着的撬胎棒我们也可以换。', 'PUBLISHED', @seed_time - INTERVAL 97 HOUR, @seed_time - INTERVAL 97 HOUR),
  (34, 21, '纸模型展撤场后，几块完整的灰卡板可以接着用', '边角被切过，但中间还留着大约一本练习册那么大的空白。适合做小底座和拍摄背景。已按厚度分了三叠，来时带个文件袋，楼道风大容易吹散。', 'PUBLISHED', @seed_time - INTERVAL 50 HOUR, @seed_time - INTERVAL 50 HOUR),
  (35, 15, '概率题里的“不放回”，我用三张饭票总算演明白了', '两张蓝票一张白票，先摸到哪张会改变下一次的比例。昨天讲到这里同桌突然听懂了，但画树状图时又忘了把分母改掉。大家有没有同样适合带到讨论课的小道具？', 'PUBLISHED', @seed_time - INTERVAL 91 HOUR, @seed_time - INTERVAL 91 HOUR),
  (36, 7, '运动会志愿者的水站，杯子怎么摆才不会一碰倒一排？', '第一次负责弯道外侧的桌子，试摆时发现横着排，前面的人一伸手就带倒后排。我想改成错开两列，每列只放半桌。想听实际做过补给的同学讲讲。', 'PUBLISHED', @seed_time - INTERVAL 40 HOUR, @seed_time - INTERVAL 40 HOUR),
  (37, 11, '借阅室门口那把透明伞我认错了，想换回来', '伞柄都是白的，打开才看见这把少了一根绑带。我的绑带上缝过一针蓝线。如果你也拿错了，回帖说一下伞套颜色，我们约在原来的伞架换。', 'PUBLISHED', @seed_time - INTERVAL 103 HOUR, @seed_time - INTERVAL 103 HOUR),
  (38, 22, '焊接练习板剩了两块，想换一小截热缩管', '板子是新手用的直插元件，没有通电焊过。我做电源线还差十厘米左右的细热缩管，颜色无所谓。可以在开放实验室碰面，也欢迎第一次用烙铁的同学来练手。', 'PUBLISHED', @seed_time - INTERVAL 34 HOUR, @seed_time - INTERVAL 34 HOUR),
  (39, 18, '问卷里的“偶尔”到底有多常见？来帮我们改成一句人话', '有人把每月一次算偶尔，也有人觉得每周一次才算。我们的场景是去校外吃晚饭，目前改成“过去七天有几晚”，想请最近刚返校的人看看遇到假期该怎么填。', 'PUBLISHED', @seed_time - INTERVAL 65 HOUR, @seed_time - INTERVAL 65 HOUR),
  (40, 19, '种子交换角收到了几袋没写名字的香草', '袋子上只有播种月份，我们不打算猜品种分给别人。想找原来的同学补一张小卡，写下叶子气味和阳台朝向也行。顺便征集几个干净的小纸袋，手折的就很好。', 'PUBLISHED', @seed_time - INTERVAL 55 HOUR, @seed_time - INTERVAL 55 HOUR),
  (41, 4, '第一次记社团流水，垫付的钱该写在买东西还是报销那天？', '同一个同学先垫了海报钱，两天后从活动经费里拿回去。我在表里记了两行，合计时看起来像花了两遍。有没有财务同学愿意分享一张只留列名的记账表？

举个例子，队友周一付了十八块印海报，周四我把十八块还给她。现在我的“本周支出”算出三十六块。我不想删掉其中一天，因为到月底还得回答谁垫着钱。如果你们的办法只用一本纸账也行，按这两天说一下怎么记，我照着抄到表里试试。', 'PUBLISHED', @seed_time - INTERVAL 14 HOUR, @seed_time - INTERVAL 14 HOUR),
  (42, 16, '洗净的试管刷去哪儿晾，不会碰到别人已经洗好的玻璃器皿？', '实验台旁的挂架老是满的，我上节课把刷子平放在水槽边，结果毛一直湿着。想问问同一间教室的高年级同学，你们一般怎么分开晾和标记小组？', 'PUBLISHED', @seed_time - INTERVAL 121 HOUR, @seed_time - INTERVAL 121 HOUR),
  (43, 24, '给第一次来鼓楼的朋友：这两个叫“礼堂”的地方别走混', '接交换生时我们各自在一扇红门前等了十分钟，后来才知道地图里还有个相近的名字。现在给朋友发位置，我都会多写一句旁边是哪栋楼。你遇过更容易混的地名吗？', 'PUBLISHED', @seed_time - INTERVAL 70 HOUR, @seed_time - INTERVAL 70 HOUR),
  (44, 20, '招一个肯给诗朗读按暂停键的搭子', '排练的时候我自己听不出来哪里气口不够。想请你坐在最后一排，听不清就举手，我从那句再来。只读两首，约二十分钟；也可以换我帮你听一次试讲。', 'PUBLISHED', @seed_time - INTERVAL 21 HOUR, @seed_time - INTERVAL 21 HOUR),
  (45, 6, '柜台寄来的小纸箱别拆扁，我想做一排抽屉隔层', '深度二十厘米左右最好，快递单记得先撕掉。周五实验课后我推小车来收，已经凑够大箱子，现在只要能直立放笔的小号箱。', 'PUBLISHED', @seed_time - INTERVAL 106 HOUR, @seed_time - INTERVAL 106 HOUR),
  (46, 13, '宿舍椅背螺丝总松，先看垫圈是不是装反了', '公共工具柜有一把短柄内六角，比长柄容易伸进去。我昨天拧了半天，最后才发现垫圈留在纸箱里。想知道同型号椅子的同学当初留了几片，方便对照一下。', 'PUBLISHED', @seed_time - INTERVAL 33 HOUR, @seed_time - INTERVAL 33 HOUR),
  (47, 23, '课程展示计时铃想换成手势，最后两分钟用什么最清楚？', '我们试讲时铃声把正在说话的同学吓了一跳。现在想做剩两分钟、剩半分钟两张提示牌，坐最后一排也能看见。除了用不同颜色，画什么形状比较好认？', 'PUBLISHED', @seed_time - INTERVAL 67 HOUR, @seed_time - INTERVAL 67 HOUR),
  (48, 25, '天文社观测记录本征集一张阴天也能写满的例子', '有新同学看不到星就不知道写什么。风向、云层移动和远处楼顶的能见度其实都值得记。我想用两页不同天气的记录做迎新样本，欢迎隐掉姓名后分享一页。', 'PUBLISHED', @seed_time - INTERVAL 41 HOUR, @seed_time - INTERVAL 41 HOUR),
  (49, 14, '周末想走一遍老校舍的门牌，有没有人愿意负责念地图？', '我手上是一份十年前的校园手绘图，准备沿着标注找三处还能辨认的门牌。走不远，主要会停下来拍字。想找一个对建筑沿革好奇的人，最后一起标出变动的路口。', 'PUBLISHED', @seed_time - INTERVAL 130 HOUR, @seed_time - INTERVAL 130 HOUR),
  (50, 26, '换物摊的价格牌做好了，谁愿意远远帮我认一次字？', '我把数字剪成了粗体，最小的一张只有饭卡那么大。近看没问题，担心隔着摊位会把三块看成八块。午后我在活动室贴一排，路过看一眼，告诉我第一个认错的是哪张就好。

我把三张牌在同一张纸上各印了一次，照片里看着比实物大。方便的话把手机搁在胳膊伸直的位置，扫一眼再说读到了什么。价钱本身还没定，这一轮只改字，不收预订。', 'PUBLISHED', @seed_time - INTERVAL 47 HOUR, @seed_time - INTERVAL 47 HOUR);

INSERT INTO post_tags(post_id, tag, slot) VALUES
  (1, '校医院', 0),
  (1, '校园服务', 1),
  (2, '闲置转让', 0),
  (2, '教材', 1),
  (3, '数模竞赛', 0),
  (3, '组队', 1),
  (4, '志愿服务', 0),
  (4, '图书馆', 1),
  (5, '鼓楼', 0),
  (5, '模型制作', 1),
  (6, '摄影', 0),
  (6, '社团', 1),
  (7, '自然观察', 0),
  (7, '仙林', 1),
  (9, '学习交流', 0),
  (9, '线性代数', 1),
  (10, '骑行', 0),
  (10, '校园路线', 1),
  (11, '自习地点', 0),
  (11, '图书馆', 1),
  (12, '校史', 0),
  (12, '鼓楼', 1),
  (13, '设备互助', 0),
  (13, '维修', 1),
  (14, '志愿服务', 0),
  (14, '无障碍', 1),
  (15, '自习搭子', 0),
  (15, '学习交流', 1),
  (16, '失物招领', 0),
  (16, '电子制作', 1),
  (17, '访谈', 0),
  (17, '通勤', 1),
  (18, '实验课', 0),
  (18, '宿舍', 1),
  (19, '社团', 0),
  (19, '办事流程', 1),
  (20, '语言交换', 0),
  (20, '校园生活', 1),
  (21, '闲置转让', 0),
  (21, '骑行', 1),
  (22, '观影', 0),
  (22, '组队', 1),
  (23, '摄影', 0),
  (23, '天文', 1),
  (24, '维修', 0),
  (24, '志愿服务', 1),
  (25, '失物招领', 0),
  (25, '通勤', 1),
  (26, '闲置转让', 0),
  (26, '社团', 1),
  (27, '阅读', 0),
  (27, '组队', 1),
  (28, '摄影', 0),
  (28, '失物招领', 1),
  (29, '设备互助', 0),
  (29, '宿舍', 1),
  (30, '旧书交换', 0),
  (30, '志愿服务', 1),
  (31, '语言交换', 0),
  (31, '组队', 1),
  (32, '印刷', 0),
  (32, '摄影', 1),
  (33, '骑行', 0),
  (33, '闲置转让', 1),
  (34, '模型制作', 0),
  (34, '材料交换', 1),
  (35, '学习交流', 0),
  (35, '概率', 1),
  (36, '志愿服务', 0),
  (36, '校园运动', 1),
  (38, '电子制作', 0),
  (38, '材料交换', 1),
  (39, '访谈', 0),
  (39, '学习交流', 1),
  (40, '自然观察', 0),
  (40, '材料交换', 1),
  (41, '社团', 0),
  (41, '表格', 1),
  (42, '实验课', 0),
  (42, '校园服务', 1),
  (43, '鼓楼', 0),
  (43, '校园路线', 1),
  (44, '朗读', 0),
  (44, '组队', 1),
  (45, '材料交换', 0),
  (45, '宿舍', 1),
  (46, '维修', 0),
  (46, '宿舍', 1),
  (47, '课程展示', 0),
  (47, '无障碍', 1),
  (48, '天文', 0),
  (48, '自然观察', 1),
  (49, '校史', 0),
  (49, '摄影', 1),
  (50, '旧书交换', 0),
  (50, '印刷', 1);

INSERT INTO post_files(post_id,file_id,sort_order) VALUES (1,29,0),(10,33,0),(11,34,0),(50,35,0);

INSERT INTO posts(id,author_id,title,content,status,comments_closed,created_at,updated_at) VALUES
  (51,2,'给我家猫拍了张证件照，感觉它比我更适合上学','我妈说要一张正脸，拿去印在行李牌上。我蹲了一下午，最后是我爸在镜头后面撕了一包海苔。现在全家在争论要不要把领口那撮毛修整齐。','PUBLISHED',0,@seed_time - INTERVAL 19 MINUTE,@seed_time - INTERVAL 19 MINUTE),
  (52,33,'炒面怎么炒才能根根分开啊','理想效果如图。我自己做的夹起来是一整个饼，已经少煮了一分钟了。有没有人能从面下锅那步开始教我……','PUBLISHED',0,@seed_time - INTERVAL 54 MINUTE,@seed_time - INTERVAL 54 MINUTE),
  (53,5,'球进框前的半秒，你们更喜欢哪一张？','第一张是室内逆光，第二张把天也收进去了。做篮球社招新封面，上面还要留一块地方放字。我原本投第一张，排了一版又开始纠结。','PUBLISHED',0,@seed_time - INTERVAL 118 MINUTE,@seed_time - INTERVAL 118 MINUTE),
  (54,25,'一起认星那晚大家问的三张壁纸','按群里的顺序找齐了，银河、星轨，还有那张适合放桌面图标的蓝色夜空。第二张拿来讲长曝光很直观，有人一眼就找到了北边。下回观星会我想先带大家用纸星图，有兴趣的话留个言，我看看要印几份。','PUBLISHED',0,@seed_time - INTERVAL 247 MINUTE,@seed_time - INTERVAL 247 MINUTE),
  (55,10,'如果能把一间书店搬进学校','我会选这种有点暗的木架子，再留一张不用点饮料也可以坐的长桌。你们逛过哪家特别愿意多待一会儿的店？','PUBLISHED',0,@seed_time - INTERVAL 343 MINUTE,@seed_time - INTERVAL 343 MINUTE),
  (56,12,'旧书摊的书签背面，四选一','打算裁成很窄的竖条，背面盖日期章。麻烦报一下图号就行，今晚去试印！正面可以写一句留给下一位读者的话。','PUBLISHED',0,@seed_time - INTERVAL 508 MINUTE,@seed_time - INTERVAL 508 MINUTE),
  (57,9,'收一对山地车的挡泥板，快拆的最好','车是图里这个架型，后轮上面没装货架。下过雨从北边绕回来，背包上一道直线实在太整齐了。仙林面交，带车去试。','PUBLISHED',0,@seed_time - INTERVAL 674 MINUTE,@seed_time - INTERVAL 674 MINUTE),
  (58,23,'在咖啡馆到底能不能看得进书','刚开始那二十分钟效率奇高，后来光顾着研究邻桌的拉花了。还是图书馆适合我。','PUBLISHED',0,@seed_time - INTERVAL 918 MINUTE,@seed_time - INTERVAL 918 MINUTE),
  (59,31,'想借唱片机听完外公留下来的半面唱片','家里这台转到一半就开始慢。唱片有点旧，我担心继续试会划坏它。浦口这边有没有可以预约试听的地方？我自己带清洁刷过去。','PUBLISHED',0,@seed_time - INTERVAL 1177 MINUTE,@seed_time - INTERVAL 1177 MINUTE),
  (60,22,'调音台这排小旋钮，第一次碰的时候我也懵','今晚小剧场空了一小时。我可以带刚进社的同学认一下输入和返听，想来的说下平时负责什么乐器，我好提前找线。','PUBLISHED',0,@seed_time - INTERVAL 1433 MINUTE,@seed_time - INTERVAL 1433 MINUTE),
  (61,3,'清灰之前请先拍张照，尤其是前面板那一角','拆的时候觉得一眼就记得，半小时后盯着几根小插头开始翻主板说明书。附一张机箱内部的参考图，有相同经历的让我知道我不孤单。','PUBLISHED',0,@seed_time - INTERVAL 1701 MINUTE,@seed_time - INTERVAL 1701 MINUTE),
  (62,8,'有哪一首歌你一定要听一遍现场？','我之前一直觉得合唱会盖过主唱，上次站在后排，那段副歌响起的时候还是跟着唱完了。嗓子哑了两天。','PUBLISHED',0,@seed_time - INTERVAL 2051 MINUTE,@seed_time - INTERVAL 2051 MINUTE),
  (63,17,'结对写代码的时候另一个人做什么','刚试了半小时，最后变成两个人在抢一个键盘。大家真的会定时交换吗？下一次打算让旁边的人专门想反例。','PUBLISHED',0,@seed_time - INTERVAL 2458 MINUTE,@seed_time - INTERVAL 2458 MINUTE),
  (64,34,'边角料能做个什么？','创客空间留了一点窄木条，长的也就前臂那么长。上次做了一排照片夹，这回想找个能用得上的小东西。来征集一下想法。','PUBLISHED',0,@seed_time - INTERVAL 2737 MINUTE,@seed_time - INTERVAL 2737 MINUTE),
  (65,15,'找一个和我一样发不过网的球友','刚上完选修课。周末上午练一筐发球，轮着捡，打累了就坐边上聊会儿。有多一支拍子。','PUBLISHED',0,@seed_time - INTERVAL 2966 MINUTE,@seed_time - INTERVAL 2966 MINUTE),
  (66,14,'找一本小时候读过的蓝皮书','故事里有人坐着纸折的小船从家门口出发。依稀记得封面是蓝的，书脊上的字已经掉光了。翻了两排旧书也没找到，有人看过吗？','PUBLISHED',0,@seed_time - INTERVAL 3644 MINUTE,@seed_time - INTERVAL 3644 MINUTE),
  (67,19,'翻到小白刚来我家的时候','那会儿一只手就能托住。现在它往键盘上一横，我得拿出另一块键盘才能交作业。','PUBLISHED',0,@seed_time - INTERVAL 4175 MINUTE,@seed_time - INTERVAL 4175 MINUTE),
  (68,24,'一大束花分到每个桌上，连酱菜瓶也派上用场了','最开始还打算合资去买花瓶，收拾完桌面发现大家都有各自的玻璃罐。现在每天轮到谁开窗谁换水。','PUBLISHED',0,@seed_time - INTERVAL 4798 MINUTE,@seed_time - INTERVAL 4798 MINUTE),
  (69,7,'夜里最想吃一碗带汤的','轮完班就惦记这一口，汤里要有胡椒。鼓楼附近晚上九点以后还有哪家热汤面开着？','PUBLISHED',0,@seed_time - INTERVAL 5293 MINUTE,@seed_time - INTERVAL 5293 MINUTE),
  (70,26,'把山里的照片翻出来，假装放了三天假','清内存清出的一组。爬的时候一直想回去，坐回电脑前只想把车票再买一次。你们一般怎么存照片？我现在按日期找根本记不住是哪天。','PUBLISHED',0,@seed_time - INTERVAL 6022 MINUTE,@seed_time - INTERVAL 6022 MINUTE),
  (71,20,'有没有人只读书的后记','等人时翻了四五本后记，发现有的作者讲自己怎么写完这本书，比书里写的还好玩。想凑一场只读后记的分享会。','PUBLISHED',0,@seed_time - INTERVAL 6610 MINUTE,@seed_time - INTERVAL 6610 MINUTE),
  (72,13,'有线键盘偶发连击，换了根线就好了','拆轴器都摆出来了，最后用室友的线试了一下，连打两页没再出过毛病。记录一下，也许有人能少拆一回。','PUBLISHED',0,@seed_time - INTERVAL 7690 MINUTE,@seed_time - INTERVAL 7690 MINUTE),
  (73,18,'口述史访谈要逐字记吗？','回听的时候觉得停顿特别有意思，可全标在文稿里面又读不下去。做过访谈的同学会保留到什么程度？','PUBLISHED',0,@seed_time - INTERVAL 8317 MINUTE,@seed_time - INTERVAL 8317 MINUTE),
  (74,32,'第一次跑完十公里，中间走了两次','跑到七公里的时候有人跟我说前面拐个弯就是补给站。结果拐了三个弯。不过最后一公里真的挺开心的。','PUBLISHED',0,@seed_time - INTERVAL 9451 MINUTE,@seed_time - INTERVAL 9451 MINUTE),
  (75,37,'找两个愿意慢慢读剧情的队友','有麦，下课以后能玩一小时左右。上一队开场动画还没播完就全进下一关了，我到现在都不知道自己在救谁。','PUBLISHED',0,@seed_time - INTERVAL 10422 MINUTE,@seed_time - INTERVAL 10422 MINUTE),
  (76,33,'放假回家第一件事就是翻冰箱','剩菜放一起热一热，再打两个蛋，好像就有了正经做一顿饭的感觉。发给我妈她只问我锅洗没洗。','PUBLISHED',0,@seed_time - INTERVAL 11849 MINUTE,@seed_time - INTERVAL 11849 MINUTE),
  (77,16,'化学楼门口捡到一串带小鲸鱼的钥匙','已交给一楼值班老师，报一下钥匙数量和挂件颜色就可以认领。帮忙转给今天来上实验课的朋友吧。','PUBLISHED',0,@seed_time - INTERVAL 82 MINUTE,@seed_time - INTERVAL 82 MINUTE),
  (78,6,'训练本上除了重量还记什么？','有一组明明比上周轻，做起来却更费劲。打算把前一天睡了多久也写下来，过一个月再看。','PUBLISHED',0,@seed_time - INTERVAL 12371 MINUTE,@seed_time - INTERVAL 12371 MINUTE),
  (79,36,'有没有带黑板又能小声讨论的空教室','两个人推结构题，想边画边讲，纸不够大。最好在鼓楼，能提前预约的话就更好了。','PUBLISHED',0,@seed_time - INTERVAL 13984 MINUTE,@seed_time - INTERVAL 13984 MINUTE),
  (80,11,'周末五人场缺一个，门将轮着来','场地已经约好，水平差不多是传到脚下还得停三次。球衣带深色的就行，迟到一会也没关系。','PUBLISHED',0,@seed_time - INTERVAL 15400 MINUTE,@seed_time - INTERVAL 15400 MINUTE),
  (81,38,'琴房门口的谱子是谁的','夹了两张手写的指法，我没敢动，拿透明袋子包好放在前台了。','PUBLISHED',0,@seed_time - INTERVAL 183 MINUTE,@seed_time - INTERVAL 183 MINUTE),
  (82,14,'一张地图上扎满去过的地方，会舍不得搬宿舍吗','室友毕业前把所有图钉都拔下来了，纸上剩下一堆小孔。对着窗户看还挺像星图的。','PUBLISHED',0,@seed_time - INTERVAL 16710 MINUTE,@seed_time - INTERVAL 16710 MINUTE),
  (83,25,'露营那晚最亮的其实是隔壁的帐篷','说好了一起等流星，一聊起来谁都没注意看天。第二天复盘照片时才发现有一条很短的亮线。','PUBLISHED',0,@seed_time - INTERVAL 18122 MINUTE,@seed_time - INTERVAL 18122 MINUTE),
  (84,42,'想拿手冲壶换个小容量的','手上这一把一个人用太大了，最好是细口的。苏州校区可以带来互相试一下。','PUBLISHED',0,@seed_time - INTERVAL 19326 MINUTE,@seed_time - INTERVAL 19326 MINUTE),
  (85,4,'周五去南站，想拼早上六点半的车','从鼓楼南门走，我一个双肩包，可以再带两个人。具体车次私聊对一下。','PUBLISHED',0,@seed_time - INTERVAL 299 MINUTE,@seed_time - INTERVAL 299 MINUTE),
  (86,5,'终于给这张花找到了合适的裁法','一直想把整朵都拍进去，缩小后反而看不清。做头像的时候干脆只留这一点粉色。','PUBLISHED',0,@seed_time - INTERVAL 21530 MINUTE,@seed_time - INTERVAL 21530 MINUTE),
  (87,35,'趴下看世界的角度','网上存的图。看了半天才发现自己也跟着歪了头。','PUBLISHED',0,@seed_time - INTERVAL 22800 MINUTE,@seed_time - INTERVAL 22800 MINUTE),
  (88,2,'给下学期留一本空白本','交换摊会放一本接力手账，每个路过的人可以写一页。第一页写什么好？怕我开了个太正经的头，后面大家都不敢乱画。','PUBLISHED',0,@seed_time - INTERVAL 24013 MINUTE,@seed_time - INTERVAL 24013 MINUTE),
  (89,29,'二楼麻辣烫窗口能单买芝麻酱吗','想拌一楼买的凉面。今天排我前面的同学端着个小纸杯走了，没好意思追上去问。','PUBLISHED',0,@seed_time - INTERVAL 36 MINUTE,@seed_time - INTERVAL 36 MINUTE),
  (90,21,'出一卷没拆封的描图纸，换杯酸奶就好','买材料多下了一单，宽度是四十五厘米。模型室附近可以直接拿。','PUBLISHED',0,@seed_time - INTERVAL 389 MINUTE,@seed_time - INTERVAL 389 MINUTE),
  (91,8,'法语角今天有点好笑','抽到的题是怎么形容一台坏了的空调。最后大家轮流演了一遍冷风和热风，一个生词也没用上。','PUBLISHED',0,@seed_time - INTERVAL 793 MINUTE,@seed_time - INTERVAL 793 MINUTE),
  (92,43,'有人知道南边球门后面那片草有没有修过吗','上周踢飞的球到现在都没找到，橙色的，球上有一条签字笔画的线。','PUBLISHED',0,@seed_time - INTERVAL 1292 MINUTE,@seed_time - INTERVAL 1292 MINUTE),
  (93,10,'收一本旧版的《长日将尽》','想要细长开本那一版。封面折过没事，有批注更好。可以用我手头的《别让我走》换。','PUBLISHED',0,@seed_time - INTERVAL 1539 MINUTE,@seed_time - INTERVAL 1539 MINUTE),
  (94,22,'室友睡着以后我才知道自己的空格键有多响','刚把旧键盘换回来了。有没有手感不那么软的静音轴推荐，想先买几颗试试。','PUBLISHED',0,@seed_time - INTERVAL 2206 MINUTE,@seed_time - INTERVAL 2206 MINUTE),
  (95,12,'周末交换摊少一个看包的人，已补齐','谢谢大家！后面还有同学想来的话，直接来逛就好。收摊前半小时会把剩下能送的书放在靠门那张桌上。','PUBLISHED',1,@seed_time - INTERVAL 3233 MINUTE,@seed_time - INTERVAL 3233 MINUTE),
  (96,41,'找一部几乎没有对白的电影做课堂介绍','老师说时长不限，我只有五分钟介绍时间。最好是看一个片段就能聊起来的。','PUBLISHED',0,@seed_time - INTERVAL 4083 MINUTE,@seed_time - INTERVAL 4083 MINUTE),
  (97,30,'谢谢昨天在校车上提醒我拿伞的同学','愣了半天没来得及说谢谢。这是我这个学期唯一一把还没丢的伞。','PUBLISHED',0,@seed_time - INTERVAL 4780 MINUTE,@seed_time - INTERVAL 4780 MINUTE),
  (98,27,'请问打印店能只换一页胶装内页吗','交完才发现目录少了附录，装订得特别牢，自己不敢拆。','PUBLISHED',0,@seed_time - INTERVAL 5630 MINUTE,@seed_time - INTERVAL 5630 MINUTE),
  (99,3,'有一袋多余的网线，短的居多','整理工具柜翻出来的，最长两米。需要的私聊说长度，我带去活动室。','PUBLISHED',0,@seed_time - INTERVAL 7138 MINUTE,@seed_time - INTERVAL 7138 MINUTE),
  (100,44,'收过期杂志做拼贴，广告页也行','想给社刊做一个全是剪报字的封面。剪完会把成品拍给你看。','PUBLISHED',0,@seed_time - INTERVAL 8295 MINUTE,@seed_time - INTERVAL 8295 MINUTE),
  (101,9,'从东门进来的朋友注意，弯道边的树枝已经清掉了','昨天回来的时候看到师傅在收尾。雨后那段砖路还是会滑，我现在都绕看台走。','PUBLISHED',0,@seed_time - INTERVAL 9110 MINUTE,@seed_time - INTERVAL 9110 MINUTE),
  (102,28,'床帘买多长才不会拖到桌子上','还没回学校，忘了量。有没有人方便报个大概高度，感谢。','PUBLISHED',0,@seed_time - INTERVAL 10378 MINUTE,@seed_time - INTERVAL 10378 MINUTE),
  (103,34,'球场边那副黑框眼镜在我这','打完最后一场发现的，已经装进眼镜盒。说下镜腿上贴的是什么图案，明天我带给你。','PUBLISHED',0,@seed_time - INTERVAL 11644 MINUTE,@seed_time - INTERVAL 11644 MINUTE),
  (104,15,'一道题写了三页，最后发现第一行抄错了','旁边同学把我草稿纸翻过来，在背面写了个大大的负号。','PUBLISHED',0,@seed_time - INTERVAL 13193 MINUTE,@seed_time - INTERVAL 13193 MINUTE),
  (105,17,'第一次把自己的小工具给别人用','第一个反馈是找不到退出按钮。第二个是为什么不能把它拖大一点。今晚先把这两件事做了。','PUBLISHED',0,@seed_time - INTERVAL 14933 MINUTE,@seed_time - INTERVAL 14933 MINUTE),
  (106,23,'图书馆一楼靠门的位置冷不冷？','背包装不下外套了，在犹豫要不要把那本厚词典拿出来。','PUBLISHED',0,@seed_time - INTERVAL 15290 MINUTE,@seed_time - INTERVAL 15290 MINUTE),
  (107,4,'有社团需要十几个透明胸牌套吗','活动办完空下来的，挂绳颜色不太统一。可以一次拿走，也可以只拿几个。','PUBLISHED',0,@seed_time - INTERVAL 17331 MINUTE,@seed_time - INTERVAL 17331 MINUTE),
  (108,7,'早上五点半的鼓楼谁在练口琴','旋律很熟，回宿舍一路都在哼。想知道歌名，开头应该是两声很长的高音。','PUBLISHED',0,@seed_time - INTERVAL 18213 MINUTE,@seed_time - INTERVAL 18213 MINUTE),
  (109,26,'下雨天你们都去哪跑步','我已经在宿舍楼下绕了三圈，同一只猫看了我三次。','PUBLISHED',0,@seed_time - INTERVAL 21443 MINUTE,@seed_time - INTERVAL 21443 MINUTE),
  (110,18,'你记得入学第一顿吃的什么吗','我妈记得比我清楚，连当时坐的哪张桌子都能指出来。想听听大家的。','PUBLISHED',0,@seed_time - INTERVAL 25706 MINUTE,@seed_time - INTERVAL 25706 MINUTE);
INSERT INTO post_tags(post_id,tag,slot) VALUES
  (51,'猫',0),
  (51,'摄影',1),
  (52,'今天吃什么',0),
  (52,'浦口',1),
  (53,'摄影',0),
  (53,'篮球',1),
  (54,'天文',0),
  (54,'壁纸',1),
  (55,'读书会',0),
  (55,'书店',1),
  (56,'读书会',0),
  (56,'摄影',1),
  (57,'骑行',0),
  (57,'二手',1),
  (58,'自习地点',0),
  (58,'咖啡',1),
  (59,'音乐',0),
  (59,'浦口',1),
  (60,'乐队',0),
  (60,'设备互助',1),
  (61,'电脑维修',0),
  (62,'音乐',0),
  (62,'演出',1),
  (63,'编程',0),
  (63,'学习交流',1),
  (64,'木工',0),
  (64,'苏州',1),
  (65,'网球',0),
  (65,'组队',1),
  (66,'旧书',0),
  (67,'猫',0),
  (67,'摄影',1),
  (68,'宿舍',0),
  (68,'鲜花',1),
  (69,'今天吃什么',0),
  (70,'旅行',0),
  (70,'摄影',1),
  (71,'读书会',0),
  (72,'设备互助',0),
  (72,'键盘',1),
  (73,'学习交流',0),
  (74,'跑步',0),
  (74,'苏州',1),
  (75,'组队',0),
  (75,'游戏',1),
  (76,'今天吃什么',0),
  (77,'失物招领',0),
  (77,'仙林',1),
  (78,'健身',0),
  (79,'自习地点',0),
  (79,'鼓楼',1),
  (80,'足球',0),
  (80,'组队',1),
  (81,'浦口',0),
  (81,'音乐',1),
  (82,'旅行',0),
  (82,'地图',1),
  (83,'天文',0),
  (83,'露营',1),
  (84,'咖啡',0),
  (84,'苏州',1),
  (85,'鼓楼',0),
  (85,'拼车',1),
  (86,'摄影',0),
  (87,'猫',0),
  (88,'读书会',0),
  (88,'手账',1),
  (89,'食堂',0),
  (90,'鼓楼',0),
  (90,'模型',1),
  (91,'外语',0),
  (91,'组队',1),
  (92,'足球',0),
  (93,'二手',0),
  (93,'读书会',1),
  (94,'宿舍',0),
  (94,'键盘',1),
  (95,'志愿服务',0),
  (96,'电影',0),
  (97,'失物招领',0),
  (98,'学习交流',0),
  (99,'闲置转让',0),
  (99,'设备互助',1),
  (100,'浦口',0),
  (100,'手工',1),
  (101,'骑行',0),
  (101,'校园路线',1),
  (102,'新生',0),
  (102,'宿舍',1),
  (103,'苏州',0),
  (103,'篮球',1),
  (104,'学习交流',0),
  (104,'数学',1),
  (105,'编程',0),
  (106,'自习地点',0),
  (107,'鼓楼',0),
  (107,'活动',1),
  (108,'生活',0),
  (109,'跑步',0),
  (110,'校园记忆',0);
INSERT INTO post_files(post_id,file_id,sort_order) VALUES
  (51,66,0),
  (52,67,0),
  (53,68,0),
  (53,69,1),
  (54,70,0),
  (54,71,1),
  (54,72,2),
  (55,73,0),
  (56,74,0),
  (56,75,1),
  (56,76,2),
  (56,77,3),
  (57,78,0),
  (58,79,0),
  (58,80,1),
  (59,81,0),
  (60,82,0),
  (61,83,0),
  (62,84,0),
  (63,85,0),
  (64,86,0),
  (65,87,0),
  (66,88,0),
  (67,89,0),
  (68,90,0),
  (68,91,1),
  (69,92,0),
  (70,93,0),
  (70,94,1),
  (70,95,2),
  (71,96,0),
  (72,97,0),
  (73,98,0),
  (74,99,0),
  (75,100,0),
  (76,101,0),
  (78,102,0),
  (79,103,0),
  (80,104,0),
  (82,105,0),
  (83,106,0),
  (84,107,0),
  (86,108,0),
  (87,109,0),
  (88,110,0);

INSERT INTO replies(id, post_id, author_id, parent_reply_id, root_reply_id, content, created_at) VALUES
  (1, 1, 3, NULL, NULL, '西门进去先别排取药的队，往左边导诊台走。我上次就是在那里刷预约单取的号，机器在柱子后面，从门外看不见。', @seed_time - INTERVAL 177 HOUR),
  (2, 1, 2, 1, 1, '找到了，确实被柱子挡住了。谢谢你特地说了一句先别排队，我把这条置顶，其他同学也能先看到。', @seed_time - INTERVAL 175 HOUR),
  (3, 2, 14, NULL, NULL, '我下学期要修这门，想翻一下下册的例句。要是书还在，午饭后我带个布袋过去。', @seed_time - INTERVAL 6 HOUR),
  (4, 2, 10, 3, 3, '在的，我把两本都带着。笔记最多的那几页夹了票根，你可以先看那里。', @seed_time - INTERVAL 4 HOUR),
  (5, 3, 18, NULL, NULL, '我做过排队观察。我们当时把“去窗口问菜价又离开”和“排到一半离开”分开记，数据才说得通。', @seed_time - INTERVAL 23 HOUR),
  (6, 3, 17, 5, 5, '这个区分很有用！我们原表只有进和出两列。下次一起吃饭的时候能带那张空表吗？', @seed_time - INTERVAL 20 HOUR),
  (7, 5, 5, NULL, NULL, '我印节目单也遇过，先关掉自动增强再扫一次。我们那台的自动模式会把浅灰当成纸纹一起去掉。', @seed_time - INTERVAL 9 HOUR),
  (8, 6, 2, NULL, NULL, '我有六十厘米的白银双面板，夹子不够的话也能带一个。拍完可以直接还到读书会的柜子。', @seed_time - INTERVAL 8 HOUR),
  (9, 6, 5, 8, 8, '白面就行！我带夹子。到排练厅先拍一张黑衣服的看看，再决定摆哪边。', @seed_time - INTERVAL 7 HOUR),
  (10, 7, 25, NULL, NULL, '我认鸟不行，但可以负责记方位。之前记天象时用手绘桥和树的位置，比回去看“左边第二棵”好认。', @seed_time - INTERVAL 16 HOUR),
  (11, 9, 3, NULL, NULL, '可以在透明文件袋上画一根箭头，下面换两张不同的方格纸。推过去时不用反复擦掉原向量。', @seed_time - INTERVAL 12 HOUR),
  (12, 10, 6, NULL, NULL, '刚从看台那边推车回来。地砖已经不积水了，排水口旁边还有泥，图里蓝色那条线好走。', @seed_time - INTERVAL 1 HOUR),
  (13, 11, 17, NULL, NULL, '靠楼梯的第二排我昨天下午用过，临过道的两个都有电。窗边最后一个孔松，充电头得扶着。', @seed_time - INTERVAL 3 HOUR),
  (14, 11, 2, 13, 13, '收到，我先把第二排补上。窗边那个我下次带台灯再试，免得把松动标成可用。', @seed_time - INTERVAL 2 HOUR),
  (15, 11, 23, NULL, NULL, '谢谢这张图，约自习的时候终于能说清“坐哪一排”了。周末我帮你看东边隔间。', @seed_time - INTERVAL 1 HOUR),
  (16, 12, 20, NULL, NULL, '先看影子再看门房可能更好辨认。旧展册里有一张同角度的，我去阅览室时帮你比对一下。', @seed_time - INTERVAL 49 HOUR),
  (17, 13, 22, NULL, NULL, '能不能先量一下键帽内侧两根卡脚的间距？我那块报废键盘还在，尺寸对的话可以把方向键留给你。', @seed_time - INTERVAL 7 HOUR),
  (18, 14, 24, NULL, NULL, '我带过第一次来看病的交换生，他们最容易犹豫的是检验窗口前的岔路。我可以按卡片从头走一次。', @seed_time - INTERVAL 59 HOUR),
  (19, 15, 2, NULL, NULL, '这种节奏挺适合我。可以带自己的题吗？我最近想把数据库课记混的几个概念讲顺。', @seed_time - INTERVAL 24 HOUR),
  (20, 15, 23, 19, 19, '当然，最后五分钟轮流讲就行。遇上没人学过的课反而好，讲清楚才算真懂。', @seed_time - INTERVAL 21 HOUR),
  (21, 17, 4, NULL, NULL, '刚坐过一次末班车，等车时间其实记不准，但我知道上一节课几点下课。问具体经历会让我好回答很多。', @seed_time - INTERVAL 10 HOUR),
  (22, 20, 8, NULL, NULL, '我被问过“汤自己盛”，一开始以为要另买汤。把窗口说的和旁边同学补充的分两列，口气会更自然。', @seed_time - INTERVAL 17 HOUR),
  (23, 21, 9, NULL, NULL, '我的货架正好只空左侧，吃过晚饭能过去试一下吗？要是会碰后轮就不勉强。', @seed_time - INTERVAL 3 HOUR),
  (24, 23, 5, NULL, NULL, '南看台最上面两阶有栏杆，我拍校运会时是往下挪三阶才避开顶棚。你先试偏西的楼梯。', @seed_time - INTERVAL 5 HOUR),
  (25, 24, 6, NULL, NULL, '量了下我的那根，两个铆钉之间是十四厘米。我带整把伞来，省得拆完发现拿错。', @seed_time - INTERVAL 97 HOUR),
  (26, 26, 4, NULL, NULL, '我把五块放外层，一块放内层，另外用一张纸记开摊时带了多少。收摊时先扣掉这笔才是当天流水。', @seed_time - INTERVAL 23 HOUR),
  (27, 30, 10, NULL, NULL, '上册每章头两页有铅笔字，下册全空。这种我会贴张纸写明使用情况，让下一位自己选。', @seed_time - INTERVAL 19 HOUR),
  (28, 32, 21, NULL, NULL, '我有同一页在两种纸上的印样，灰边在哑粉上明显得多。可以先比纸，再决定要不要重新导出。', @seed_time - INTERVAL 65 HOUR),
  (29, 34, 13, NULL, NULL, '想要两块做工具托盘，厚一点的就行。我带刀垫过去现场裁小，边角一并带走。', @seed_time - INTERVAL 39 HOUR),
  (30, 36, 19, NULL, NULL, '我们把杯子摆成短斜线，一次只补一列。比斜线更重要的是留一小段空桌面给递水的人放手。', @seed_time - INTERVAL 31 HOUR),
  (31, 38, 3, NULL, NULL, '工具盒里有细的黑管，换一块板就够了。需要的话我顺手带热风枪，在实验台上一起收缩。', @seed_time - INTERVAL 30 HOUR),
  (32, 41, 26, NULL, NULL, '我的表里“费用发生”和“实际付给谁”分两列。垫付只算一次支出，还款那行只冲掉欠款就不会翻倍。', @seed_time - INTERVAL 9 HOUR),
  (33, 43, 14, NULL, NULL, '我现在约人会写“门口右手边有石阶”，再发一张门牌附近的图。光发红门确实很容易等错。', @seed_time - INTERVAL 63 HOUR),
  (34, 47, 24, NULL, NULL, '半分钟那张可以把沙漏画成快空了，远处就算读不清字也能认出来。我愿意坐后排试一遍。', @seed_time - INTERVAL 54 HOUR),
  (35, 50, 5, NULL, NULL, '从三米外先看到的是白底那排。三和八的上半截太像，试试把三的中间横画短些。', @seed_time - INTERVAL 42 HOUR),
  (36, 1, 3, 2, 1, '我今天路过时看见导诊台旁边也贴了西门平面图，可以顺手拍张图记位置。', @seed_time - INTERVAL 172 HOUR),
  (37, 1, 4, 1, 1, '昨天我也是从西门进去的，早上人少，先找导诊台很省时间。', @seed_time - INTERVAL 170 HOUR),
  (38, 1, 2, 36, 1, '我下次去的时候留意一下，也把平面图的位置补进帖文。', @seed_time - INTERVAL 168 HOUR);

INSERT INTO replies(id,post_id,author_id,parent_reply_id,root_reply_id,content,created_at) VALUES
  (39,51,35,NULL,NULL,'简历上特长那一栏怎么写',@seed_time - INTERVAL 1045 SECOND),
  (40,51,2,39,39,'能听见两扇门外打开的冰箱。',@seed_time - INTERVAL 950 SECOND),
  (41,51,3,39,39,'熟练使用键盘，同时按下二十多个键',@seed_time - INTERVAL 855 SECOND),
  (42,51,19,NULL,NULL,'别修！那是它自己梳的领结。',@seed_time - INTERVAL 760 SECOND),
  (43,51,5,NULL,NULL,'给它留点白边，印出来裁切会吃掉一点点耳朵',@seed_time - INTERVAL 665 SECOND),
  (44,51,2,43,43,'差点忘了这个。我等下把原图往里缩一圈。',@seed_time - INTERVAL 570 SECOND),
  (45,51,10,NULL,NULL,'我们读书会还缺个馆长，明天来上班吧',@seed_time - INTERVAL 475 SECOND),
  (46,51,35,45,45,'请问馆长接受摸头吗',@seed_time - INTERVAL 380 SECOND),
  (47,51,2,46,45,'看心情，有时候还会没收借书证',@seed_time - INTERVAL 285 SECOND),
  (48,51,9,NULL,NULL,'我妈也是这样，行李箱上拴三张猫照片，机场绝对认不错。',@seed_time - INTERVAL 190 SECOND),
  (49,51,31,NULL,NULL,'投保留一票。这个小眼神好认真',@seed_time - INTERVAL 95 SECOND),
  (50,52,24,NULL,NULL,'捞出来先摊开，别闷在漏勺里。菜和面分开炒试试。',@seed_time - INTERVAL 2778 SECOND),
  (51,52,33,50,50,'破案了，我一直把面留在锅里等着切菜。',@seed_time - INTERVAL 2315 SECOND),
  (52,52,4,NULL,NULL,'我直接买蒸过的面，回来抖散就行',@seed_time - INTERVAL 1852 SECOND),
  (53,52,31,NULL,NULL,'你的饼呢，想看实物对比',@seed_time - INTERVAL 1389 SECOND),
  (54,52,33,53,53,'实物已经销毁，下次一定',@seed_time - INTERVAL 926 SECOND),
  (55,52,7,NULL,NULL,'一整个饼翻面很方便啊哈哈哈',@seed_time - INTERVAL 463 SECOND),
  (56,53,21,NULL,NULL,'一！右上那片黑底放白字应该很好看。',@seed_time - INTERVAL 6069 SECOND),
  (57,53,6,NULL,NULL,'第二张像下课脱了书包就能去打的场地。招新我选二。',@seed_time - INTERVAL 5058 SECOND),
  (58,53,5,57,57,'有道理，希望没打过的人也愿意来。',@seed_time - INTERVAL 4046 SECOND),
  (59,53,9,NULL,NULL,'喜欢一，感觉下一秒能听见球网响。',@seed_time - INTERVAL 3035 SECOND),
  (60,53,26,NULL,NULL,'都用，一个做封面一个做报名表的头图。',@seed_time - INTERVAL 2023 SECOND),
  (61,53,5,60,60,'这个我怎么没想到，省得选了！',@seed_time - INTERVAL 1012 SECOND),
  (62,54,19,NULL,NULL,'报名两人。上次手机亮度调到最低还是刺眼，想试试纸的。',@seed_time - INTERVAL 12703 SECOND),
  (63,54,25,62,62,'给你们留两份。记得带夹子，风一吹纸很容易折。',@seed_time - INTERVAL 10586 SECOND),
  (64,54,17,NULL,NULL,'星轨那张是拍一整晚吗？',@seed_time - INTERVAL 8469 SECOND),
  (65,54,25,64,64,'这种一般是很多张短曝光叠起来的。下次我拿自己那组半小时的给你演示。',@seed_time - INTERVAL 6352 SECOND),
  (66,54,5,NULL,NULL,'第三张做锁屏刚好，时间能放在最上面',@seed_time - INTERVAL 4235 SECOND),
  (67,54,2,NULL,NULL,'要是打算印厚一点的纸我可以把读书会剩下的卡纸带来。',@seed_time - INTERVAL 2118 SECOND),
  (68,55,14,NULL,NULL,'我会留一个可以蹲着翻书的角落，最底下那排总有惊喜。',@seed_time - INTERVAL 15435 SECOND),
  (69,55,20,NULL,NULL,'还想要一个不用看人的结账区。我买的书名有时很难解释。',@seed_time - INTERVAL 10290 SECOND),
  (70,55,10,69,69,'你成功引起了我的好奇',@seed_time - INTERVAL 5145 SECOND),
  (71,56,2,NULL,NULL,'二。章正好能盖在下面那一块。',@seed_time - INTERVAL 26670 SECOND),
  (72,56,5,NULL,NULL,'四，缩小看最清楚。',@seed_time - INTERVAL 22860 SECOND),
  (73,56,23,NULL,NULL,'2',@seed_time - INTERVAL 19050 SECOND),
  (74,56,31,NULL,NULL,'我投一，感觉像我们小时候去的书店。',@seed_time - INTERVAL 15240 SECOND),
  (75,56,12,71,71,'刚拿红色的印泥试了下，是挺好看！',@seed_time - INTERVAL 11430 SECOND),
  (76,56,9,NULL,NULL,'可以做成一套吗，四张都想要',@seed_time - INTERVAL 7620 SECOND),
  (77,56,10,76,76,'我手头有一盒窄纸条，可以先打十套。',@seed_time - INTERVAL 3810 SECOND),
  (78,57,13,NULL,NULL,'我有一副拆下来的，前面那块有道白印，要不要过来看看？',@seed_time - INTERVAL 30330 SECOND),
  (79,57,9,78,78,'可以！只要没裂就行，私聊你了。',@seed_time - INTERVAL 20220 SECOND),
  (80,57,26,NULL,NULL,'背包那条线我太熟了，有次还差点印在白衬衫上。',@seed_time - INTERVAL 10110 SECOND),
  (81,58,42,NULL,NULL,'我只能在咖啡馆写东西，背书完全不行。',@seed_time - INTERVAL 41310 SECOND),
  (82,58,17,NULL,NULL,'把电脑充电器放宿舍，效率立刻上来了。',@seed_time - INTERVAL 27540 SECOND),
  (83,58,23,82,82,'试过，然后就开始盯着右下角的电量……',@seed_time - INTERVAL 13770 SECOND),
  (84,59,38,NULL,NULL,'琴房隔壁听音室有一台，我上周还在用。先去前台预约。',@seed_time - INTERVAL 47080 SECOND),
  (85,59,31,84,84,'谢谢！我晚点去问，还以为那间只放光盘。',@seed_time - INTERVAL 23540 SECOND),
  (86,60,31,NULL,NULL,'我负责贝斯，能讲一下为什么台下听得见台上听不见吗？',@seed_time - INTERVAL 57320 SECOND),
  (87,60,22,86,86,'能，正好从这个讲。你带上琴来试更直观。',@seed_time - INTERVAL 28660 SECOND),
  (88,61,22,NULL,NULL,'补充一句，要拍清楚插头上的小字。我上次只拍了张远景。',@seed_time - INTERVAL 76545 SECOND),
  (89,61,3,88,88,'哈哈哈我有一张拍得特别清楚的手指头',@seed_time - INTERVAL 51030 SECOND),
  (90,61,13,NULL,NULL,'有些板子附的那个小转接座就是救星。',@seed_time - INTERVAL 25515 SECOND),
  (91,62,31,NULL,NULL,'只要是有铜管的前奏，现场一下就不一样了。',@seed_time - INTERVAL 82040 SECOND),
  (92,62,20,NULL,NULL,'我想听一次没有扩音的室内乐。',@seed_time - INTERVAL 41020 SECOND),
  (93,63,3,NULL,NULL,'我们用二十分钟轮换，一人敲一人看测试。旁边的人手里给支笔。',@seed_time - INTERVAL 110610 SECOND),
  (94,63,17,93,93,'刚试了，给支笔这个办法特别有用。',@seed_time - INTERVAL 73740 SECOND),
  (95,63,15,NULL,NULL,'我一般负责问你刚才为什么这么写，然后他自己就把错找出来了。',@seed_time - INTERVAL 36870 SECOND),
  (96,64,13,NULL,NULL,'做一排能插明信片的小底座呢？上面锯一道浅槽。',@seed_time - INTERVAL 109480 SECOND),
  (97,64,34,96,96,'正好有人需要桌牌，我去量一下纸板厚度。',@seed_time - INTERVAL 54740 SECOND),
  (98,65,6,NULL,NULL,'球我有，拍子想借一下，周日可以吗',@seed_time - INTERVAL 118640 SECOND),
  (99,65,15,98,98,'可以，具体几点私聊你。',@seed_time - INTERVAL 59320 SECOND),
  (100,67,35,NULL,NULL,'长大后的照片也想看！',@seed_time - INTERVAL 167000 SECOND),
  (101,67,19,100,100,'等我把它从路由器上请下来。',@seed_time - INTERVAL 83500 SECOND),
  (102,68,33,NULL,NULL,'果酱瓶泡一会儿就能把标签撕干净，我这还有三个。',@seed_time - INTERVAL 143940 SECOND),
  (103,69,4,NULL,NULL,'往地铁口走的那家馄饨还开，九点半去过一次。',@seed_time - INTERVAL 158790 SECOND),
  (104,70,5,NULL,NULL,'按年份和地方建文件夹，文件名再留日期。每次挑十张单独存一份。',@seed_time - INTERVAL 180660 SECOND),
  (105,71,10,NULL,NULL,'可以留十分钟让大家猜书名吗？',@seed_time - INTERVAL 264400 SECOND),
  (106,71,20,105,105,'好玩，那我先把封面都包起来。',@seed_time - INTERVAL 132200 SECOND),
  (107,72,3,NULL,NULL,'我也遇到过，最后发现是扩展坞的问题。',@seed_time - INTERVAL 230700 SECOND),
  (108,73,18,NULL,NULL,'问过指导老师了，先留原版，另存一份删掉不影响意思的重复词。',@seed_time - INTERVAL 249510 SECOND),
  (109,74,26,NULL,NULL,'恭喜！最后一公里听见有人喊就特别容易冲快。',@seed_time - INTERVAL 378040 SECOND),
  (110,74,32,109,109,'是的，跑完去找包才发现腿已经不听使唤了。',@seed_time - INTERVAL 189020 SECOND),
  (111,75,17,NULL,NULL,'我连路边的告示牌都要读，算我一个',@seed_time - INTERVAL 312660 SECOND),
  (112,76,24,NULL,NULL,'我妈会直接给我打视频检查灶台。',@seed_time - INTERVAL 355470 SECOND),
  (113,77,6,NULL,NULL,'我转到班群了，小鲸鱼好眼熟。',@seed_time - INTERVAL 3280 SECOND),
  (114,77,16,113,113,'谢谢！有人说下午过去认一下。',@seed_time - INTERVAL 1640 SECOND),
  (115,79,4,NULL,NULL,'图书馆有讨论室，预约的时候可以选带白板的。',@seed_time - INTERVAL 419520 SECOND),
  (116,80,43,NULL,NULL,'我守门！但是没手套，谁有多的？',@seed_time - INTERVAL 616000 SECOND),
  (117,80,11,116,116,'带了两副，来吧。',@seed_time - INTERVAL 308000 SECOND),
  (118,81,31,NULL,NULL,'我帮你问下昨天排练那一组。',@seed_time - INTERVAL 5490 SECOND),
  (119,82,25,NULL,NULL,'把那张纸贴在灯罩外面应该会很好看。',@seed_time - INTERVAL 501300 SECOND),
  (120,84,32,NULL,NULL,'我的是三百毫升的，回头带来给你看看。',@seed_time - INTERVAL 579780 SECOND),
  (121,87,2,NULL,NULL,'猫猫的下巴原来这么小一点',@seed_time - INTERVAL 684000 SECOND),
  (122,88,12,NULL,NULL,'画个圈，让后面的人接着画。',@seed_time - INTERVAL 960520 SECOND),
  (123,88,2,122,122,'好！万一最后变成了一个煎鸡蛋呢',@seed_time - INTERVAL 480260 SECOND),
  (124,89,33,NULL,NULL,'我上回问过，可以，窗口有个加料的单子。',@seed_time - INTERVAL 1080 SECOND),
  (125,90,4,NULL,NULL,'要是还在的话我拿，原味可以吗？',@seed_time - INTERVAL 15560 SECOND),
  (126,90,21,125,125,'好呀，给你留着。',@seed_time - INTERVAL 7780 SECOND),
  (127,93,2,NULL,NULL,'下次开摊我帮你留意一下。',@seed_time - INTERVAL 46170 SECOND),
  (128,94,13,NULL,NULL,'你先拿我那块试轴板回去敲两天吧。',@seed_time - INTERVAL 66180 SECOND),
  (129,95,10,NULL,NULL,'我可以早点来，结束了要先走。',@seed_time - INTERVAL 129320 SECOND),
  (130,95,12,129,129,'时间刚好，算上你人就够了。',@seed_time - INTERVAL 64660 SECOND),
  (131,96,5,NULL,NULL,'看看《红气球》？片段单独拿出来也很有意思。',@seed_time - INTERVAL 122490 SECOND),
  (132,98,21,NULL,NULL,'先问店里还能不能裁，一般得切掉一点书脊再装一遍。',@seed_time - INTERVAL 168900 SECOND),
  (133,99,22,NULL,NULL,'还剩半米的吗，想把路由器挪到上面去。',@seed_time - INTERVAL 285520 SECOND),
  (134,99,3,133,133,'有两根，都给你吧。',@seed_time - INTERVAL 142760 SECOND),
  (135,101,19,NULL,NULL,'谢谢，早上过来已经可以正常走了。',@seed_time - INTERVAL 273300 SECOND),
  (136,102,23,NULL,NULL,'每栋楼的床好像不一样，你先问问楼号。',@seed_time - INTERVAL 311340 SECOND),
  (137,104,17,NULL,NULL,'这个故事我在程序里也经历过，少了个等号。',@seed_time - INTERVAL 395790 SECOND),
  (138,105,3,NULL,NULL,'下次把安装包也发我，我来试试旧电脑。',@seed_time - INTERVAL 447990 SECOND),
  (139,107,18,NULL,NULL,'我可以拿六个吗，周末访谈刚好用得上。',@seed_time - INTERVAL 519930 SECOND),
  (140,109,32,NULL,NULL,'休息一天，理直气壮。',@seed_time - INTERVAL 643290 SECOND),
  (141,110,2,NULL,NULL,'番茄鸡蛋面，当时以为排队最长的窗口一定最好吃。',@seed_time - INTERVAL 1028240 SECOND),
  (142,110,9,NULL,NULL,'根本没吃上，在宿舍装车装到食堂打烊。',@seed_time - INTERVAL 514120 SECOND);
UPDATE posts SET pinned_reply_id=43 WHERE id=51;
UPDATE posts SET pinned_reply_id=50 WHERE id=52;

UPDATE posts SET pinned_reply_id=1 WHERE id=1;

INSERT INTO post_interactions(user_id,target_type,target_id,type,created_at)
SELECT r.author_id,'POST',p.id,'LIKE',MIN(r.created_at)
FROM replies r JOIN posts p ON p.id=r.post_id WHERE r.id<=38 AND r.author_id<>p.author_id
GROUP BY r.author_id,p.id;

INSERT INTO post_interactions(user_id,target_type,target_id,type,created_at) VALUES
  (2,'POST',5,'MARK',@seed_time - INTERVAL 855 MINUTE),
  (2,'POST',15,'MARK',@seed_time - INTERVAL 1815 MINUTE),
  (2,'POST',30,'MARK',@seed_time - INTERVAL 1575 MINUTE),
  (3,'POST',10,'MARK',@seed_time - INTERVAL 75 MINUTE),
  (3,'POST',38,'MARK',@seed_time - INTERVAL 1995 MINUTE),
  (5,'POST',11,'MARK',@seed_time - INTERVAL 195 MINUTE),
  (8,'POST',11,'MARK',@seed_time - INTERVAL 195 MINUTE),
  (9,'POST',11,'MARK',@seed_time - INTERVAL 195 MINUTE),
  (10,'POST',11,'MARK',@seed_time - INTERVAL 195 MINUTE),
  (11,'POST',11,'MARK',@seed_time - INTERVAL 195 MINUTE),
  (13,'POST',11,'MARK',@seed_time - INTERVAL 195 MINUTE),
  (19,'POST',11,'MARK',@seed_time - INTERVAL 195 MINUTE),
  (21,'POST',11,'MARK',@seed_time - INTERVAL 195 MINUTE),
  (23,'POST',11,'MARK',@seed_time - INTERVAL 195 MINUTE),
  (24,'POST',11,'MARK',@seed_time - INTERVAL 195 MINUTE),
  (7,'POST',1,'LIKE',@seed_time - INTERVAL 11715 MINUTE),
  (10,'POST',1,'LIKE',@seed_time - INTERVAL 11715 MINUTE),
  (23,'POST',1,'LIKE',@seed_time - INTERVAL 11715 MINUTE),
  (4,'POST',1,'MARK',@seed_time - INTERVAL 11715 MINUTE),
  (9,'POST',1,'MARK',@seed_time - INTERVAL 11715 MINUTE),
  (6,'POST',10,'MARK',@seed_time - INTERVAL 75 MINUTE),
  (14,'POST',10,'LIKE',@seed_time - INTERVAL 75 MINUTE),
  (19,'POST',10,'LIKE',@seed_time - INTERVAL 75 MINUTE),
  (6,'POST',24,'MARK',@seed_time - INTERVAL 6435 MINUTE),
  (3,'POST',24,'LIKE',@seed_time - INTERVAL 6435 MINUTE),
  (4,'POST',41,'MARK',@seed_time - INTERVAL 795 MINUTE),
  (7,'POST',14,'MARK',@seed_time - INTERVAL 3675 MINUTE),
  (9,'POST',7,'MARK',@seed_time - INTERVAL 1155 MINUTE),
  (10,'POST',50,'LIKE',@seed_time - INTERVAL 2775 MINUTE),
  (22,'POST',13,'MARK',@seed_time - INTERVAL 495 MINUTE),
  (2,'REPLY',1,'LIKE',@seed_time - INTERVAL 175 HOUR),
  (4,'REPLY',1,'LIKE',@seed_time - INTERVAL 170 HOUR),
  (3,'REPLY',2,'LIKE',@seed_time - INTERVAL 172 HOUR);

INSERT INTO post_interactions(user_id,target_type,target_id,type,created_at)
SELECT u.id,'POST',p.id,kind.action,
       TIMESTAMPADD(SECOND, TIMESTAMPDIFF(SECOND,p.created_at,@seed_time)*MOD(u.id*17+p.id,97) DIV 100,p.created_at)
FROM posts p CROSS JOIN users u CROSS JOIN (SELECT 'LIKE' action UNION ALL SELECT 'MARK') kind
WHERE p.id>50 AND u.id>1 AND u.id<>p.author_id
  AND MOD(CRC32(CONCAT(p.id,kind.action,u.id)),100) <
      CASE WHEN kind.action='MARK' THEN IF(p.id IN (54,61,72,99),35,MOD(p.id*11,10))
           WHEN p.id IN (51,53,54,67,74) THEN 48 ELSE MOD(p.id*13,28) END;
INSERT INTO post_interactions(user_id,target_type,target_id,type,created_at)
SELECT u.id,'REPLY',r.id,'LIKE',
       TIMESTAMPADD(SECOND, TIMESTAMPDIFF(SECOND,r.created_at,@seed_time)*MOD(u.id*19+r.id,97) DIV 100,r.created_at)
FROM replies r CROSS JOIN users u
WHERE r.id>38 AND u.id>1 AND u.id<>r.author_id
  AND MOD(CRC32(CONCAT(r.id,'/',u.id)),100)<IF(r.id IN (43,50),33,MOD(r.id,12));

UPDATE replies r SET like_count=(
  SELECT COUNT(*) FROM post_interactions i WHERE i.target_type='REPLY' AND i.target_id=r.id AND i.type='LIKE'
);

UPDATE posts p SET
  reply_count=(SELECT COUNT(*) FROM replies r LEFT JOIN replies root ON root.id=r.root_reply_id
               WHERE r.post_id=p.id AND r.status='PUBLISHED'
                 AND (r.root_reply_id IS NULL OR root.status='PUBLISHED')),
  like_count=(SELECT COUNT(*) FROM post_interactions i
              WHERE i.target_type='POST' AND i.target_id=p.id AND i.type='LIKE'),
  mark_count=(SELECT COUNT(*) FROM post_interactions i
              WHERE i.target_type='POST' AND i.target_id=p.id AND i.type='MARK'),
  updated_at=COALESCE((SELECT MAX(r.created_at) FROM replies r WHERE r.post_id=p.id),p.created_at);

INSERT INTO tasks(id, requester_id, category, matching_mode, title, description, campus, location, delivery_location,
                  deadline, delivery_deadline, reward_type, reward_description, reward_amount, completion_standard, requires_proof,
                  route_hint, provider_id, accepted_at, completed_at, cancelled_at, cancellation_reason, rejection_reason, status, created_at, updated_at) VALUES
  (1, 2, 'ERRAND', 'DIRECT_ACCEPT', '从图书馆取回读书会的展签样稿', '上周借给展陈组校对的六张样稿已经装进牛皮纸袋。我临时要带新生参观，想请从图书馆往教学区走的同学顺带一程。纸面有铅笔批注，请平放，别对折。', '仙林', '图书馆一楼服务台', '逸夫楼连廊', @seed_time - INTERVAL 137 HOUR, @seed_time - INTERVAL 137 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 20, '对照袋口的六个编号，把纸袋交给读书会值班同学。', 1, '走东侧连廊避开楼梯口的人流，纸袋写着“展签二校”。', 3, @seed_time - INTERVAL 151 HOUR, @seed_time - INTERVAL 148 HOUR, NULL, NULL, NULL, 'COMPLETED', @seed_time - INTERVAL 155 HOUR, @seed_time - INTERVAL 148 HOUR),
  (2, 3, 'AGENCY', 'APPLICATION', '替电子社递交两间教室的借用回执', '社团准备分组试装套件，借用单上列了两间教室。纸质单我已签好，麻烦到值班窗口递交并核对两间是否都登记。窗口如果只批了一间，先留言告诉我具体是哪一间。', '仙林', '学生活动中心值班窗', NULL, @seed_time + INTERVAL 12 HOUR, @seed_time + INTERVAL 12 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 18, '回传有房间号的回执，说明两间教室各自的登记结果。', 0, NULL, 4, @seed_time - INTERVAL 70 HOUR, NULL, NULL, NULL, NULL, 'DISPUTED', @seed_time - INTERVAL 76 HOUR, @seed_time - INTERVAL 63 HOUR),
  (3, 12, 'AGENCY', 'APPLICATION', '旧书交换日想请人试走志愿者签到路线', '我把签到桌移到连廊后，新来的志愿者可能找不到。想请第一次来的人拿着指示卡走一遍，把第一次停下来找路的位置记下来，现场不用登记个人资料。', '仙林', '图书馆西连廊', NULL, @seed_time + INTERVAL 72 HOUR, @seed_time + INTERVAL 72 HOUR + INTERVAL 1 DAY, 'FREE', NULL, NULL, '从入口走到签到桌，反馈一处最难辨认的指示。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'PENDING_REVIEW', @seed_time - INTERVAL 22 HOUR, @seed_time - INTERVAL 22 HOUR),
  (4, 5, 'ERRAND', 'APPLICATION', '把话剧社的节目单送到小剧场侧门', '彩排时前台要按节目单试报幕。打印店已把四十份分成两包，请在彩排开始前交给拿蓝夹板的场务。如果场务没到，先在站内联系我，侧门没有代收架。', '仙林', '南门文印店', '黑匣子剧场侧门', @seed_time - INTERVAL 112 HOUR, @seed_time - INTERVAL 112 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 26, '场务点清两包，并在群内确认收到。', 0, '从操场一侧进，不要把节目单留在门外。', 6, @seed_time - INTERVAL 126 HOUR, NULL, @seed_time - INTERVAL 103 HOUR, 'BREACH_REFUND', NULL, 'CANCELLED', @seed_time - INTERVAL 130 HOUR, @seed_time - INTERVAL 103 HOUR),
  (6, 6, 'AGENCY', 'DIRECT_ACCEPT', '帮我看一眼北棚大件的取货时段', '快递站把几件大件临时挪到了北棚，通知里没写晚课后能不能取。顺路经过的同学帮忙看一下棚边公告，记下取货时段和需要带的材料即可。', '仙林', '北区快递站', NULL, @seed_time - INTERVAL 44 HOUR, @seed_time - INTERVAL 44 HOUR + INTERVAL 1 DAY, 'FREE', NULL, NULL, '告诉我公告上的时间，以及是否需要取件码以外的材料。', 0, NULL, NULL, NULL, NULL, @seed_time - INTERVAL 50 HOUR, 'REQUESTER_CANCELLED', NULL, 'CANCELLED', @seed_time - INTERVAL 62 HOUR, @seed_time - INTERVAL 50 HOUR),
  (7, 11, 'AGENCY', 'APPLICATION', '想请同学替缺席的人完成讲座签到', '我们组有两个人撞了实验课，报名后才发现讲座要现场核验。我想请到场的同学顺手给他们也记个到，之后我再把笔记发过去。', '鼓楼', '鼓楼报告厅入口', NULL, @seed_time - INTERVAL 80 HOUR, @seed_time - INTERVAL 80 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 12, '把缺席成员登记为到场。', 0, NULL, NULL, NULL, NULL, NULL, NULL, '讲座需本人现场登记，不能替缺席成员签到。', 'REJECTED', @seed_time - INTERVAL 98 HOUR, @seed_time - INTERVAL 95 HOUR),
  (8, 2, 'TUTORING', 'APPLICATION', '一起把读书会海报的三处小字调到能印出来', '手机预览时很清楚，印到 A5 之后两行活动地点挤成了一团。我会带排版源文件和上次印坏的样张，想找有实际印刷经验的同学面对面一起改，最后当场试印一份。

我想试两版：一版保留现在的两栏，另一版把时间和地点排成一行。第一次试印以后，我们站到公告板前读一遍，再决定哪版留。请在申请里说你用过哪种排版工具，我好提前把文件导成能打开的格式。', '仙林', '图书馆一楼讨论区', NULL, @seed_time + INTERVAL 11 DAY, @seed_time + INTERVAL 11 DAY + INTERVAL 1 DAY, 'ONLINE', NULL, 24, 'A5 黑白试样上能分清两场活动的地点，保留可编辑文件。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 16 HOUR, @seed_time - INTERVAL 16 HOUR),
  (9, 3, 'TUTORING', 'DIRECT_ACCEPT', '陪我排查一次旧电脑合盖后外接屏不亮', '同一条线接室友的电脑是好的，我想从电源设置和显示输出开始一项项排除。手边有转接头和另一块屏幕，希望你带着我自己操作，把最后能复现的步骤记下来。

现在能稳定重现的是接电源、接显示器、合盖等五秒，再按外接键盘。拔掉转接头重插有时候能亮，但那样就丢了现场。希望先记录一次原样，再改一项试一项。资料都存在我自己的电脑上，现场我来输入密码。', '仙林', '计算机楼开放工位', NULL, @seed_time + INTERVAL 5 DAY, @seed_time + INTERVAL 5 DAY + INTERVAL 1 DAY, 'ONLINE', NULL, 15, '合盖和唤醒各试两轮，留下设置记录或仍可复现的最短步骤。', 0, NULL, 17, @seed_time - INTERVAL 4 HOUR, NULL, NULL, NULL, NULL, 'IN_PROGRESS', @seed_time - INTERVAL 46 HOUR, @seed_time - INTERVAL 4 HOUR),
  (10, 2, 'ERRAND', 'DIRECT_ACCEPT', '把预订好的三本旧书带到交换摊', '文学院资料室帮我留了三本散文集，摊位刚开没人能走开。书都贴好了绿色便签，带到后请交给摊上管登记本的同学，别混进自由交换那一箱。', '仙林', '文学院资料室', '图书馆西连廊', @seed_time + INTERVAL 60 HOUR, @seed_time + INTERVAL 60 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 10, '登记本写下三个书名，摊主点收。', 0, '资料室只需报“交换摊”，不收款。', 3, @seed_time - INTERVAL 7 HOUR, NULL, NULL, NULL, NULL, 'PENDING_CONFIRMATION', @seed_time - INTERVAL 42 HOUR, @seed_time - INTERVAL 2 HOUR),
  (11, 21, 'ERRAND', 'DIRECT_ACCEPT', '借小推车运两块展板，路上要过一道坡', '模型已经拆掉，剩下两块九十厘米长的空展板。一个人抱着看不见脚下，希望借一辆平板推车一起走，到了我负责卸。来之前告诉我车面宽度。', '鼓楼', '建筑馆材料室', '鼓楼展廊', @seed_time + INTERVAL 12 HOUR, @seed_time + INTERVAL 12 HOUR + INTERVAL 1 DAY, 'OFFLINE', '线下支付推车使用费，交回时结清。', NULL, '展板边角完整到达，推车当场归还。', 0, '优先走无台阶的西门。', NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 8 HOUR, @seed_time - INTERVAL 8 HOUR),
  (12, 8, 'TUTORING', 'APPLICATION', '找人用中文扮一回迷路的游客，让我练口译', '作业里最难的是对方说到一半改目的地。我准备了两张地图，你随便挑一条路、用平时说话的速度问，我口译给搭档听。十五分钟一轮，结束可以互换。', '仙林', '外语楼共享桌', NULL, @seed_time + INTERVAL 16 DAY, @seed_time + INTERVAL 16 DAY + INTERVAL 1 DAY, 'FREE', NULL, NULL, '完整走完两段问路对话，指出一次容易漏译的转折。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 3 HOUR, @seed_time - INTERVAL 3 HOUR),
  (13, 22, 'AGENCY', 'APPLICATION', '替硬件兴趣组清点公共柜里的转接头', '借用表上的“转接头”没写两端接口，下一组到柜子前才发现不合用。想请认得常用接口的同学带着表就地核对；遇到认不出的单列，别拿出去试。', '仙林', '电子楼开放实验室', NULL, @seed_time + INTERVAL 18 HOUR, @seed_time + INTERVAL 18 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 16, '按两端接口和数量整理一张清单，把不确定的型号标出来。', 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 9 HOUR, @seed_time - INTERVAL 9 HOUR),
  (14, 18, 'TUTORING', 'APPLICATION', '听一遍我的访谈开场，挑出听起来像暗示答案的问法', '我要去食堂做等餐体验访谈，试问室友时大家都顺着我的猜测回答。想找没看过提纲的同学当被访者，聊完指出哪句话让你觉得我想听某个答案。

原提纲还有一句“是不是觉得校车等太久”，我自己读都觉得在替别人下结论。希望能试出一种问法，让觉得班次很合适的人也愿意说原因。结束后可以把手写的反馈直接带走，我只留修改后的题目。', '鼓楼', '社会学院楼下长桌', NULL, @seed_time + INTERVAL 20 DAY, @seed_time + INTERVAL 20 DAY + INTERVAL 1 DAY, 'ONLINE', NULL, 12, '试访十分钟，给两道引导性问题各留一个改法。', 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 17 HOUR, @seed_time - INTERVAL 17 HOUR),
  (15, 19, 'ERRAND', 'DIRECT_ACCEPT', '顺路把两块观鸟记录板捎到湖边集合点', '木夹板不重，但太长塞不进小包。愿意的话从社团柜领两块，沿步道走到木桥，我们在那里分望远镜。下雨会提前在站内通知，不需要替我们保管过夜。', '仙林', '生命楼社团柜', '湖边木桥', @seed_time + INTERVAL 28 HOUR, @seed_time + INTERVAL 28 HOUR + INTERVAL 1 DAY, 'FREE', NULL, NULL, '两块夹板交给集合点的记录员。', 0, '走步道外圈，木桥第一张长椅见。', NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 12 HOUR, @seed_time - INTERVAL 12 HOUR),
  (16, 4, 'AGENCY', 'APPLICATION', '替换物摊试一轮找零，看看记账表会不会算重', '我会准备十张写着价格的卡片，你当买东西的同学，挑几样、换一次、再退一次。我想看表格能不能把退款和找零分开记，全程用纸片当零钱。', '鼓楼', '鼓楼活动室', NULL, @seed_time + INTERVAL 120 HOUR, @seed_time + INTERVAL 120 HOUR + INTERVAL 1 DAY, 'OFFLINE', '请你喝一杯活动室旁的热饮。', NULL, '完成购买、交换、退款三笔示例，指出对不上账的一行。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 39 HOUR, @seed_time - INTERVAL 39 HOUR),
  (17, 15, 'TUTORING', 'DIRECT_ACCEPT', '用纸片再讲一次投影，我在负号这一步卡住了', '公式我能照着抄，但向量转到另一侧以后总忘记为什么投影是负的。希望有人在白板上陪我画两个方向相反的例子，我最后自己讲一遍确认理解。', '仙林', '数学楼二层白板区', NULL, @seed_time + INTERVAL 11 DAY, @seed_time + INTERVAL 11 DAY + INTERVAL 1 DAY, 'FREE', NULL, NULL, '我能独立标出两次投影的方向，解释符号改变的原因。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 25 HOUR, @seed_time - INTERVAL 25 HOUR),
  (18, 5, 'AGENCY', 'APPLICATION', '给戏剧社的新节目单做一次后台读稿', '封面已经定稿，最担心换场时主持人按节目单念错顺序。请拿纸稿坐在侧台听一轮排练，圈出演员称呼和顺序不一致的地方。你不用会上台，也不需要改设计文件。

我把这次的校对顺序写在纸稿的右上角了：先对出场顺序，再对称呼，最后才看标点。上一场有位同学同时演两个角色，我们把演员名挪了位置，最怕主持人念成两个人。碰到这种拿不准的请直接圈出来。', '仙林', '黑匣子剧场', NULL, @seed_time + INTERVAL 8 HOUR, @seed_time + INTERVAL 8 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 22, '交回带页码的校对纸，把需要找导演确认的条目标星。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 5 HOUR, @seed_time - INTERVAL 5 HOUR),
  (19, 13, 'ERRAND', 'DIRECT_ACCEPT', '把修伞摊借的短柄内六角送回工具柜', '工具卷里是三把短柄扳手，最长的不超过一支笔。值班同学要赶去上实验课，想找往工程楼走的人带回。不要投进还书箱，柜子有人当面核对。', '仙林', '食堂外维修摊', '工程楼公共工具柜', @seed_time + INTERVAL 60 HOUR, @seed_time + INTERVAL 60 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 9, '值班员核对三种尺寸，收回工具卷。', 0, '工程楼从南侧坡道上去就是柜台。', NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 32 HOUR, @seed_time - INTERVAL 32 HOUR),
  (20, 24, 'AGENCY', 'APPLICATION', '找第一次来鼓楼的同学试走双语指路卡', '卡片正面中文背面英文，终点是礼堂的无台阶入口。你只看卡片走，我跟在后面记哪里要问路。全程约一刻钟，可以在终点用中文复盘。', '鼓楼', '鼓楼校门内', NULL, @seed_time + INTERVAL 12 HOUR, @seed_time + INTERVAL 12 HOUR + INTERVAL 1 DAY, 'FREE', NULL, NULL, '从门口走到入口，标出一处中英文说法对不上的路标。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 54 HOUR, @seed_time - INTERVAL 54 HOUR),
  (21, 10, 'ERRAND', 'DIRECT_ACCEPT', '替我把辞典送去装订铺量书脊', '辞典是借来的，封皮松了但书页齐全。这次只量书脊和问修补报价，不留书、不付款。对方看完以后请带回来，我要先和书主人确认。', '仙林', '文学院值班桌', '南门装订铺往返', @seed_time + INTERVAL 72 HOUR, @seed_time + INTERVAL 72 HOUR + INTERVAL 1 DAY, 'OFFLINE', '往返交通费按票据当面结清。', NULL, '原书带回，记下预计工期和布面、纸面两种报价。', 0, '书上已套透明袋，别贴胶带。', NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 4 HOUR, @seed_time - INTERVAL 4 HOUR),
  (22, 9, 'TUTORING', 'APPLICATION', '陪新生练一次车链掉了怎么把车推回去', '我们准备给骑行小组做一次保养入门，希望找平时修过通勤车的同学，在停好的车上讲怎样检查链条和刹车。车、抹布和一次性手套我都带。', '仙林', '仙林东门车棚', NULL, @seed_time + INTERVAL 7 DAY, @seed_time + INTERVAL 7 DAY + INTERVAL 1 DAY, 'ONLINE', NULL, 14, '两位新生能指认松链位置，并说出该停骑送修的情形。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 14 HOUR, @seed_time - INTERVAL 14 HOUR),
  (23, 7, 'AGENCY', 'DIRECT_ACCEPT', '给大字版导诊卡做一次坐姿视线测试', '导诊台换了展示架，我站着看挺清楚，但坐在候诊椅上正好反光。请帮我从三处座位读一下卡片上的箭头，我现场调整角度，不拍人脸。', '鼓楼', '鼓楼校医院候诊区', NULL, @seed_time + INTERVAL 96 HOUR, @seed_time + INTERVAL 96 HOUR + INTERVAL 1 DAY, 'FREE', NULL, NULL, '记录三个位置能否读清箭头，确定一个减少反光的角度。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 29 HOUR, @seed_time - INTERVAL 29 HOUR),
  (24, 26, 'ERRAND', 'APPLICATION', '换物摊撤场时带十个折好的周转箱过连廊', '箱子已经压平，用两条布带扎好，长度约六十厘米。想找一位有后货架或小推车的同学走西连廊，我在库房门口接，敞口的袋子不太好装。', '仙林', '学生活动室', '社团库房', @seed_time + INTERVAL 28 HOUR, @seed_time + INTERVAL 28 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 11, '收齐十个空箱，布带一并交还。', 0, '库房在连廊尽头左侧。', NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 22 HOUR, @seed_time - INTERVAL 22 HOUR),
  (25, 20, 'TUTORING', 'APPLICATION', '请你坐到最后一排，帮我听清朗读的尾音', '有一段句子我一口气念到底，室友说最后几个字像吞掉了。请带一支笔在打印稿上圈出听不清的位置；我再调整速度念第二遍，大概二十分钟。', '仙林', '小剧场后排', NULL, @seed_time + INTERVAL 24 DAY, @seed_time + INTERVAL 24 DAY + INTERVAL 1 DAY, 'OFFLINE', '结束后请你去剧场旁喝杯茶。', NULL, '两次朗读各做一次标记，确认还需要停顿的位置。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 51 HOUR, @seed_time - INTERVAL 51 HOUR),
  (26, 17, 'TUTORING', 'DIRECT_ACCEPT', '教我把观测表里三种日期写法整理成同一列', '三位组员分别填了斜杠、横线和中文日期，直接按列排序就乱了。我会带一份删掉姓名的副本，希望学会自己检查无效日期，以后可以重复用。', '仙林', '计算机楼讨论角', NULL, @seed_time + INTERVAL 11 DAY, @seed_time + INTERVAL 11 DAY + INTERVAL 1 DAY, 'ONLINE', NULL, 19, '用副本完成排序，保留原列并圈出无法转换的记录。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 7 HOUR, @seed_time - INTERVAL 7 HOUR),
  (27, 12, 'AGENCY', 'APPLICATION', '帮旧书摊试排两张桌子，给轮椅留出转弯位置', '场地管理员让我们先用纸胶带标轮廓，再把桌子推过去。希望你从通道入口走一遍，留意哪处书箱挡脚。推桌子由志愿组负责，不用搬重物。', '仙林', '图书馆西连廊', NULL, @seed_time + INTERVAL 8 HOUR, @seed_time + INTERVAL 8 HOUR + INTERVAL 1 DAY, 'FREE', NULL, NULL, '标出两张桌子的边线，保留一条连续可通行路线。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 44 HOUR, @seed_time - INTERVAL 44 HOUR),
  (28, 23, 'ERRAND', 'DIRECT_ACCEPT', '把计时提示牌带给下午第一组试讲同学', '我做了两张硬卡纸，一面是沙漏，一面是圆点，边角刚贴过透明胶。麻烦夹在书里送过去，不需要等完整场展示，交给坐最后一排计时的人就好。', '仙林', '教育楼资料室', '教学楼报告厅', @seed_time + INTERVAL 60 HOUR, @seed_time + INTERVAL 60 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 8, '两张提示牌平整送到，计时同学确认能分清图形。', 0, '报告厅从后门进。', NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 18 HOUR, @seed_time - INTERVAL 18 HOUR),
  (29, 14, 'AGENCY', 'APPLICATION', '帮校史展把照片背面的铅笔字逐张誊到表格里', '照片已套好保护袋，不需要取出来。请在灯下读背面的日期和地点，揣测的字用方括号标注，不要补全姓氏。我会用编号在另一台电脑上对照。

每张照片左上角有铅笔编号，表格按编号排，别按拍摄年代重排。遇到两个字的老地名读不出，可以只写第一个字和一个问号。我会留一盏小台灯，反光厉害时换个角度就能看清，不需要揭保护膜。', '鼓楼', '鼓楼校史资料室', NULL, @seed_time + INTERVAL 12 HOUR, @seed_time + INTERVAL 12 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 13, '十二张照片各有一行编号，空缺和存疑字分开记录。', 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 23 HOUR, @seed_time - INTERVAL 23 HOUR),
  (30, 16, 'ERRAND', 'DIRECT_ACCEPT', '顺路带一盒干净护目镜到实验课准备室', '上一组清洗后晾好了六副，已经装进有隔层的周转盒。老师让我上课前送去配齐工位，我在另一栋楼答辩。请水平拿，到准备室放在待领架。', '仙林', '基础实验楼值班台', '化学楼准备室', @seed_time + INTERVAL 72 HOUR, @seed_time + INTERVAL 72 HOUR + INTERVAL 1 DAY, 'FREE', NULL, NULL, '确认六个隔层都有护目镜，把周转盒交给助教。', 0, '待领架在门内左侧，走廊的架子是待清洗区。', NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 38 HOUR, @seed_time - INTERVAL 38 HOUR),
  (31, 25, 'TUTORING', 'APPLICATION', '借一次月升前的空档，教我调好三脚架的水平', '取景框里地面总是斜一点，旋紧云台又会跑。我想在白天先把流程学会，晚上不用打灯耽误同伴。架子和相机都是我自己的，带水平泡。', '仙林', '田径场南看台', NULL, @seed_time + INTERVAL 7 DAY, @seed_time + INTERVAL 7 DAY + INTERVAL 1 DAY, 'FREE', NULL, NULL, '独立完成一次调平和锁紧，换构图后能自己复位。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 46 HOUR, @seed_time - INTERVAL 46 HOUR),
  (32, 6, 'ERRAND', 'APPLICATION', '从驿站把空保温箱送回物理楼，不用取快递', '箱子已清空，只剩泡沫内衬，长度快到自行车车把那么宽。最好带小推车，我在楼下等。到站请先核对侧面的蓝色胶带，旁边还有别人同款的箱子。', '仙林', '北区驿站', '物理楼大厅', @seed_time + INTERVAL 96 HOUR, @seed_time + INTERVAL 96 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 17, '带回贴蓝胶带的空箱和配套箱盖。', 0, '大厅坡道比正门台阶方便。', NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 21 HOUR, @seed_time - INTERVAL 21 HOUR),
  (33, 8, 'AGENCY', 'APPLICATION', '帮午休法语角把十张情景卡分成两种难度', '新同学还没学过去式，原来的卡片抽到哪张全靠运气。想请你读读看，把只用现在时就能完成的分开。能指出哪一句该换简单词更好。', '仙林', '外语楼资料角', NULL, @seed_time + INTERVAL 28 HOUR, @seed_time + INTERVAL 28 HOUR + INTERVAL 1 DAY, 'OFFLINE', '带一份自制的双语情景卡作谢礼。', NULL, '两组各装一个信封，留一张标出生词的样卡。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 61 HOUR, @seed_time - INTERVAL 61 HOUR),
  (34, 19, 'TUTORING', 'DIRECT_ACCEPT', '一起辨认木桥旁录的两段鸟鸣', '两段各十秒，风声有点大，我不确定听见的是同一种。请带耳机来，我们先各写下听到的节奏，再对着图鉴比。认不出来也可以，记录依据就好。', '仙林', '生命楼标本室外', NULL, @seed_time + INTERVAL 24 DAY, @seed_time + INTERVAL 24 DAY + INTERVAL 1 DAY, 'FREE', NULL, NULL, '分别标记两段叫声的节奏和环境杂音，留下判断依据。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 49 HOUR, @seed_time - INTERVAL 49 HOUR),
  (35, 4, 'ERRAND', 'DIRECT_ACCEPT', '帮忙把盖好章的场地平面图送回鼓楼活动室', '图是 A3 横版，窗口提醒不要卷，以免盖章的位置蹭花。服务台有硬夹板可以连同带走；接收的人会拿另一块空夹板跟你换，方便你原路归还。', '鼓楼', '鼓楼场馆服务台', '活动室前台', @seed_time + INTERVAL 44 HOUR, @seed_time + INTERVAL 44 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 7, '前台点收盖章图，夹板归还服务台。', 0, '前台贴着换物摊的价目牌。', NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 15 HOUR, @seed_time - INTERVAL 15 HOUR),
  (36, 18, 'AGENCY', 'APPLICATION', '给问卷做一次手机小屏试填', '我的手机字比较小，想找平时用大字号的同学看看，多选题的最后一个选项能不能看全。填的是虚构样本，可以随时返回，我只记下页面哪里不好用。', '鼓楼', '社会学院共享桌', NULL, @seed_time + INTERVAL 8 HOUR, @seed_time + INTERVAL 8 HOUR + INTERVAL 1 DAY, 'FREE', NULL, NULL, '在大字号下完成一次试填，记下被遮住或难点到的选项。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 58 HOUR, @seed_time - INTERVAL 58 HOUR),
  (37, 21, 'TUTORING', 'APPLICATION', '模型剖面图投屏线太细，想学一次出图前的检查顺序', '我能在电脑上看清家具轮廓，投影后窗框和墙体却混在一起。请拿现成文件陪我从图层到导出顺序过一遍。我自己改线宽，再用教室投影复核。

测试页里我准备保留一段墙、一扇窗和一块家具投影，先把其它图层关掉。最后我拿试验结果自己改回整张图，你只要坐到后排告诉我还能不能看出窗框。希望讲清楚检查次序，这样下一次换教室我也能自己判断。', '鼓楼', '鼓楼建筑馆评图室', NULL, @seed_time + INTERVAL 14 DAY, @seed_time + INTERVAL 14 DAY + INTERVAL 1 DAY, 'ONLINE', NULL, 21, '用同一张测试页投影，后排能区分三种主要线宽。', 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 10 HOUR, @seed_time - INTERVAL 10 HOUR),
  (38, 15, 'AGENCY', 'DIRECT_ACCEPT', '把讨论课的十份解法按思路整理一下', '同一道题有人画图、有人用消元。我把匿名纸稿编了号，想请同学按第一步的想法分组，特别短的解法留一组我们下次讨论，不需要评判正误。', '仙林', '数学楼讨论室', NULL, @seed_time + INTERVAL 12 HOUR, @seed_time + INTERVAL 12 HOUR + INTERVAL 1 DAY, 'FREE', NULL, NULL, '所有编号各出现一次，分组表里写清每组第一步。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 72 HOUR, @seed_time - INTERVAL 72 HOUR),
  (39, 22, 'ERRAND', 'DIRECT_ACCEPT', '送两块练习板到开放实验室的防静电台', '板子没有接电，放在银色袋里，另有一个装螺丝的小袋用胶带粘在外面。想找下节去电子楼的同学带一下。实验台已有人等，不用替我插线测试。', '仙林', '电子社器材柜', '开放实验室', @seed_time + INTERVAL 72 HOUR, @seed_time + INTERVAL 72 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 12, '两袋交给值班助教，核对板角的白色编号。', 0, '进门先问防静电台，别放到焊台边。', NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 24 HOUR, @seed_time - INTERVAL 24 HOUR),
  (40, 24, 'TUTORING', 'APPLICATION', '陪交换生试写一封询问调课地点的中文邮件', '同学能听懂日常对话，写邮件却担心称呼太生硬。想请你当收件人读一遍，看能不能从正文找到课程、日期和她真正想问的问题。用虚构课名练习，不实际发送。', '鼓楼', '鼓楼外语自习室', NULL, @seed_time + INTERVAL 7 DAY, @seed_time + INTERVAL 7 DAY + INTERVAL 1 DAY, 'FREE', NULL, NULL, '完成一封主题清楚的短邮件，她能自己解释改动的两处。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 86 HOUR, @seed_time - INTERVAL 86 HOUR),
  (41, 5, 'ERRAND', 'DIRECT_ACCEPT', '把裁好的黑卡纸送到排练厅做遮光旗', '卡纸比书包宽，容易折角，我已用两块旧纸板夹住。顺路带到小剧场就好，现场有同学自己裁最后的形状，不需要工具。', '仙林', '南门装订铺', '黑匣子剧场', @seed_time + INTERVAL 96 HOUR, @seed_time + INTERVAL 96 HOUR + INTERVAL 1 DAY, 'OFFLINE', '交接时付商量好的跑腿费。', NULL, '五张黑卡纸交给灯光组，纸角能继续用夹子固定。', 0, '从剧场侧门问灯光值班。', NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 45 HOUR, @seed_time - INTERVAL 45 HOUR),
  (42, 13, 'TUTORING', 'DIRECT_ACCEPT', '想学会自己判断伞骨松的是铆钉还是线头', '这把伞收起来正常，打开后有一个角比别的低。我有针线和备用伞帽，想跟人先确认坏在哪里，再决定要不要换件。最好在有桌子的地方慢慢拆。', '仙林', '工程楼维修角', NULL, @seed_time + INTERVAL 8 DAY, @seed_time + INTERVAL 8 DAY + INTERVAL 1 DAY, 'ONLINE', NULL, 10, '指出下垂的原因，列出所需配件或当场缝回松线。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 31 HOUR, @seed_time - INTERVAL 31 HOUR),
  (43, 7, 'ERRAND', 'DIRECT_ACCEPT', '取一沓导诊室的大字卡，带到志愿者培训桌', '卡片刚塑封，十张一捆，正反都印了字。请从服务台领两捆，不拆封；培训桌上已经放好按楼层分格的盒子，培训桌的值班员会接。', '鼓楼', '鼓楼校医院服务台', '志愿者培训室', @seed_time + INTERVAL 120 HOUR, @seed_time + INTERVAL 120 HOUR + INTERVAL 1 DAY, 'FREE', NULL, NULL, '两捆卡片交齐，确认是大字版。', 0, '培训室在入口坡道旁。', NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 28 HOUR, @seed_time - INTERVAL 28 HOUR),
  (44, 26, 'AGENCY', 'APPLICATION', '试读一份换物摊公告，看看有无遗漏的取回条件', '大家最常问的是“没换出去的东西谁带走”。我重写了撤摊部分，想请没参加过的人用自己的话复述，听听哪里会被理解成可以直接扔在原地。', '仙林', '学生活动室', NULL, @seed_time + INTERVAL 44 HOUR, @seed_time + INTERVAL 44 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 9, '读完能说出寄存、取回的时段和地点，圈出一句含糊表述。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 53 HOUR, @seed_time - INTERVAL 53 HOUR),
  (45, 20, 'ERRAND', 'DIRECT_ACCEPT', '借阅室退还两本口述史，顺便带回预约书凭条', '两本书已夹好借阅条，请先在自助机操作。预约的新书要本人证件，这次不用领，只想知道架上通知写的取书期限。把归还成功的小票带回就行。', '仙林', '哲学系阅览角', '图书馆自助还书区', @seed_time + INTERVAL 8 HOUR, @seed_time + INTERVAL 8 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 6, '两本归还成功，带回小票并告知预约取书期限。', 0, '进门右侧第二台可打印凭条。', NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 63 HOUR, @seed_time - INTERVAL 63 HOUR),
  (46, 17, 'TUTORING', 'APPLICATION', '给社团写的文件整理脚本做一次手把手演示', '社员经常忘记保存原片，我想学会先在副本上试运行，再看文件改名的对照表。准备了三十张无人物的测试图片，希望从一个文件夹示范到我能自己做第二遍。', '仙林', '计算机楼开放工位', NULL, @seed_time + INTERVAL 14 DAY, @seed_time + INTERVAL 14 DAY + INTERVAL 1 DAY, 'ONLINE', NULL, 16, '保留原文件，从副本导出改名前后的对照表。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 66 HOUR, @seed_time - INTERVAL 66 HOUR),
  (47, 9, 'AGENCY', 'DIRECT_ACCEPT', '核对雨天绕行图上两个路口的文字说明', '图上画的是从东门进校园，群里有人按反方向骑。想请你从看台走向东门，看“左拐”是否仍说得通。遇到施工围栏直接原路返回，告诉我哪里要重画。', '仙林', '东门南看台', NULL, @seed_time + INTERVAL 12 HOUR, @seed_time + INTERVAL 12 HOUR + INTERVAL 1 DAY, 'FREE', NULL, NULL, '按返程顺序写下两个地标，标出方向不明的箭头。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 47 HOUR, @seed_time - INTERVAL 47 HOUR),
  (48, 23, 'TUTORING', 'APPLICATION', '用两张提示牌陪我练完五分钟课程展示', '我需要练习看到还剩半分钟时怎样收尾。你按计时器举牌就行，不用评价内容。我想连续讲两次，看看第二次能不能留出时间给最后的例子。', '仙林', '教育楼空闲讨论室', NULL, @seed_time + INTERVAL 16 DAY, @seed_time + INTERVAL 16 DAY + INTERVAL 1 DAY, 'FREE', NULL, NULL, '两次展示都记下结束时间，我能看见后排举牌。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 81 HOUR, @seed_time - INTERVAL 81 HOUR),
  (49, 10, 'AGENCY', 'APPLICATION', '帮交换摊给三套容易混的教材做版本标记', '同一本书有两种版次，封面又都是蓝的。我会带出版页复印件和可移除的标签，麻烦对照目录把版次写在书套上，别直接贴在封面。', '仙林', '图书馆西连廊', NULL, @seed_time + INTERVAL 18 HOUR, @seed_time + INTERVAL 18 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 8, '三套教材的上下册配对正确，书套贴上对应版次。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 64 HOUR, @seed_time - INTERVAL 64 HOUR),
  (50, 14, 'ERRAND', 'DIRECT_ACCEPT', '带三张校史照片的复制件去确认门牌', '展签上只差一个门牌方向，老师约在鼓楼资料室看放大后的复制件。硬封套里是三张复印纸，原片留在馆里，送到后不用等答复。', '鼓楼', '鼓楼展廊', '校史资料室', @seed_time + INTERVAL 96 HOUR, @seed_time + INTERVAL 96 HOUR + INTERVAL 1 DAY, 'FREE', NULL, NULL, '复制件交给值班老师，确认封套里三张齐全。', 0, '沿内廊走，资料室在楼梯转角。', NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 64 HOUR, @seed_time - INTERVAL 64 HOUR);

INSERT INTO tasks(id,requester_id,category,matching_mode,title,description,campus,location,delivery_location,deadline,delivery_deadline,reward_type,reward_amount,reward_description,completion_standard,requires_proof,status,created_at,updated_at) VALUES
  (51,31,'ERRAND','DIRECT_ACCEPT','去小剧场的路上能捎两副谱架吗','排练挪到小剧场了，最里面那间琴房门口还靠着两副折叠谱架，已经装好袋。走路十来分钟，我在侧门接。','浦口','艺术楼琴房','小剧场侧门',@seed_time + INTERVAL 8 HOUR,@seed_time + INTERVAL 32 HOUR,'ONLINE',12,NULL,'两副谱架交给穿灰色卫衣的领队，告诉我交接时间。',0,'OPEN',@seed_time - INTERVAL 28 MINUTE,@seed_time - INTERVAL 28 MINUTE),
  (52,32,'TUTORING','APPLICATION','求救，分组画图后图例全挤到了一起','我用 Python 画了四个子图，调了半天还是会盖住最后一列。想带电脑过去请你看下思路，作为交换我可以教你用运动手表导路线。','苏州','公共教学楼讨论区',NULL,@seed_time + INTERVAL 35 HOUR,@seed_time + INTERVAL 59 HOUR,'FREE',NULL,NULL,'我能自己把公共图例移到四张图的下方，并导出完整图片。',0,'OPEN',@seed_time - INTERVAL 47 MINUTE,@seed_time - INTERVAL 47 MINUTE),
  (53,6,'AGENCY','DIRECT_ACCEPT','借半小时左手羽毛球陪练','双打比赛前想试一下接左手的发球。我带球和备用拍，场地订好了。能来二十分钟也行，时间提前对一下。','仙林','体育馆门口',NULL,@seed_time + INTERVAL 4 HOUR,@seed_time + INTERVAL 28 HOUR,'OFFLINE',NULL,'饮料我带，你挑口味。','左右两边各练一轮发球和接发球。',0,'OPEN',@seed_time - INTERVAL 101 MINUTE,@seed_time - INTERVAL 101 MINUTE),
  (54,5,'AGENCY','APPLICATION','篮球社招新差一位帮忙拍竖图的同学','两张进球的照片都拍得太满，想补拍一组留白多一点的。排练时拍手和球就行，现场有反光板，带相机或手机都可以。','仙林','学生活动中心二楼',NULL,@seed_time + INTERVAL 52 HOUR,@seed_time + INTERVAL 76 HOUR,'ONLINE',28,NULL,'选出三张竖图，留出标题位置，发无水印原图。',1,'OPEN',@seed_time - INTERVAL 136 MINUTE,@seed_time - INTERVAL 136 MINUTE),
  (55,34,'ERRAND','DIRECT_ACCEPT','帮忙取一下做桌牌用的软木垫','两个薄信封，取件前我先跟站点确认代领。走到创客空间门口叫我一声，我下楼拿。','苏州','快递站东侧','创客空间一楼',@seed_time + INTERVAL 19 HOUR,@seed_time + INTERVAL 43 HOUR,'ONLINE',6,NULL,'核对两个信封外包装完好，当面交到我手上。',0,'OPEN',@seed_time - INTERVAL 203 MINUTE,@seed_time - INTERVAL 203 MINUTE),
  (56,10,'TUTORING','APPLICATION','想学一下怎么给二手书拍出纸张的原色','在灯下拍每一页都是黄的，窗边又反光。希望带我用手机现场试一下，书我带，两本就够了。','仙林','图书馆西连廊',NULL,@seed_time + INTERVAL 44 HOUR,@seed_time + INTERVAL 68 HOUR,'ONLINE',16,NULL,'分别在窗边和灯下拍一张，能自己重复调整白平衡。',0,'OPEN',@seed_time - INTERVAL 252 MINUTE,@seed_time - INTERVAL 252 MINUTE),
  (57,4,'ERRAND','DIRECT_ACCEPT','取十张刚覆好膜的活动桌签','店里说要等机器凉一下才能切，我得先回去看场地。路过的同学帮我数一下，少了直接跟老板说。','鼓楼','南门文印店','东楼门厅',@seed_time + INTERVAL 12 HOUR,@seed_time + INTERVAL 36 HOUR,'ONLINE',7,NULL,'十张桌签边角完整，交给活动签到桌的同学。',0,'OPEN',@seed_time - INTERVAL 297 MINUTE,@seed_time - INTERVAL 297 MINUTE),
  (58,33,'AGENCY','APPLICATION','食谱试拍，想借一双手来拌面','三脚架俯拍，只拍筷子和碗。需要你按平时的习惯把面拌匀，可能重复两三遍，十分钟够了。','浦口','学生食堂二楼',NULL,@seed_time + INTERVAL 68 HOUR,@seed_time + INTERVAL 92 HOUR,'OFFLINE',NULL,'做好的成品分你半盒。','录到一段筷子夹起面条的完整画面。',0,'OPEN',@seed_time - INTERVAL 342 MINUTE,@seed_time - INTERVAL 342 MINUTE),
  (59,22,'TUTORING','DIRECT_ACCEPT','示波器截图进了报告后字太小，求教排版','原图能看清，导出 PDF 放到双栏里就糊了。想学一下怎么只裁掉周围空白又保留刻度。','仙林','电子楼公共区',NULL,@seed_time + INTERVAL 26 HOUR,@seed_time + INTERVAL 50 HOUR,'FREE',NULL,NULL,'我能在另一个文件上独立裁切和导出。',0,'OPEN',@seed_time - INTERVAL 390 MINUTE,@seed_time - INTERVAL 390 MINUTE),
  (60,7,'ERRAND','DIRECT_ACCEPT','接一下同学从仙林带来的白大褂','装在纸袋里，有一件干净的实验服和一本笔记。车到前我会发消息，拿到以后走到北门就行。','鼓楼','校车停靠点','教学楼北门',@seed_time + INTERVAL 7 HOUR,@seed_time + INTERVAL 31 HOUR,'ONLINE',8,NULL,'当面确认袋子上的蓝色贴纸并送至北门。',0,'OPEN',@seed_time - INTERVAL 429 MINUTE,@seed_time - INTERVAL 429 MINUTE),
  (61,15,'TUTORING','APPLICATION','帮我看看网球发球的抛球动作','一发球人就往前扑。想请上过提高班的同学陪我练半小时，我带拍和球，也可以帮你捡一筐。','仙林','网球场外侧',NULL,@seed_time + INTERVAL 81 HOUR,@seed_time + INTERVAL 105 HOUR,'ONLINE',24,NULL,'看两轮动作，指出一个可以自己练习的改进点。',0,'OPEN',@seed_time - INTERVAL 480 MINUTE,@seed_time - INTERVAL 480 MINUTE),
  (62,21,'AGENCY','APPLICATION','模型上树的影子盖住入口了，想找人帮忙打光','明天要拍三张模型照片，需要另一人举一张白色卡纸，换几次位置。大约二十分钟，卡纸我有。','鼓楼','建筑馆模型室',NULL,@seed_time + INTERVAL 31 HOUR,@seed_time + INTERVAL 55 HOUR,'ONLINE',32,NULL,'棚内补拍入口、侧立面和俯视三张图。',1,'OPEN',@seed_time - INTERVAL 606 MINUTE,@seed_time - INTERVAL 606 MINUTE),
  (63,12,'AGENCY','DIRECT_ACCEPT','试一下旧书摊的盖章台会不会挡路','桌子都搬过去了，想请你背着书包从两头各走一次。盖章的时候如果后面的人过不去，我就换个位置。','仙林','图书馆西连廊',NULL,@seed_time + INTERVAL 109 HOUR,@seed_time + INTERVAL 133 HOUR,'FREE',NULL,NULL,'从两端走完，指出最窄的位置。',0,'OPEN',@seed_time - INTERVAL 699 MINUTE,@seed_time - INTERVAL 699 MINUTE),
  (64,31,'TUTORING','APPLICATION','想学怎么把左右声道音量调平','录进电脑的贝斯声总靠一边，耳机左右换过了。可以一起从输入设置看起吗？我自己带声卡。','浦口','艺术楼听音室',NULL,@seed_time + INTERVAL 96 HOUR,@seed_time + INTERVAL 120 HOUR,'ONLINE',26,NULL,'示范一次设置，复录十秒左右声道都能听清的声音。',0,'OPEN',@seed_time - INTERVAL 819 MINUTE,@seed_time - INTERVAL 819 MINUTE),
  (65,9,'ERRAND','DIRECT_ACCEPT','谁能把打气筒带到东门来','工具柜里红色的落地泵，带转接头。我们有两辆车要补气，等会我负责送回去。','仙林','车协工具柜','东门停车棚',@seed_time + INTERVAL 53 HOUR,@seed_time + INTERVAL 77 HOUR,'OFFLINE',NULL,'来回路费凭票报销。','送到东门棚下，确认转接头在袋子里。',0,'OPEN',@seed_time - INTERVAL 929 MINUTE,@seed_time - INTERVAL 929 MINUTE),
  (66,26,'AGENCY','APPLICATION','帮四个人记一组八百米分段','我们想试试前后两圈的差距，手机计时就够。各自跑一次，按号码顺序发我就行。','仙林','田径场终点线',NULL,@seed_time + INTERVAL 64 HOUR,@seed_time + INTERVAL 88 HOUR,'ONLINE',13,NULL,'记下四个人的第一圈和总用时。',0,'OPEN',@seed_time - INTERVAL 1000 MINUTE,@seed_time - INTERVAL 1000 MINUTE),
  (67,24,'ERRAND','DIRECT_ACCEPT','取一束预订好的洋桔梗','同学答辩结束要用，我在场内帮忙。已经付款，别拿成旁边那束粉玫瑰，包花纸是浅绿色的。','鼓楼','公交站旁花店','北园门口',@seed_time + INTERVAL 28 HOUR,@seed_time + INTERVAL 52 HOUR,'ONLINE',9,NULL,'核对花材和包装后交给北园入口的接待同学。',0,'OPEN',@seed_time - INTERVAL 1172 MINUTE,@seed_time - INTERVAL 1172 MINUTE),
  (68,32,'AGENCY','APPLICATION','配速不稳，找人带我匀速跑三公里','前两圈总是冲太快，想跟在能保持六分半左右的同学后面跑。时间可以按你的课表选。','苏州','操场西看台',NULL,@seed_time + INTERVAL 140 HOUR,@seed_time + INTERVAL 164 HOUR,'ONLINE',16,NULL,'一起跑完三公里，对一下每公里用时。',0,'OPEN',@seed_time - INTERVAL 1376 MINUTE,@seed_time - INTERVAL 1376 MINUTE),
  (69,34,'TUTORING','DIRECT_ACCEPT','想把小桌牌画成等轴测图','手头只有三视图，想知道画斜边的时候怎么取尺寸。我带草稿纸和三角板。','苏州','创客空间',NULL,@seed_time + INTERVAL 112 HOUR,@seed_time + INTERVAL 136 HOUR,'FREE',NULL,NULL,'一起画出一个完整的底座，剩下的我自己完成。',0,'OPEN',@seed_time - INTERVAL 1497 MINUTE,@seed_time - INTERVAL 1497 MINUTE),
  (70,16,'ERRAND','APPLICATION','两个班的空白实验本请分开送','两捆各八本，一捆扎黄绳一捆扎蓝绳。有车筐的同学方便些，到了我推小车来接。','仙林','教材科门口','化学楼大厅',@seed_time + INTERVAL 73 HOUR,@seed_time + INTERVAL 97 HOUR,'ONLINE',11,NULL,'两捆共十六本，分别交给两个班的学习委员。',0,'OPEN',@seed_time - INTERVAL 1563 MINUTE,@seed_time - INTERVAL 1563 MINUTE),
  (71,18,'AGENCY','APPLICATION','访谈前试录十分钟，帮我听听环境声','想比较窗边和走廊两个位置的收音效果。现场读一段公开的报纸就行，试听完当面删掉录音。','鼓楼','社区活动室门口',NULL,@seed_time + INTERVAL 126 HOUR,@seed_time + INTERVAL 150 HOUR,'ONLINE',30,NULL,'比较两个位置的回声和噪声，确认录音已删除。',0,'OPEN',@seed_time - INTERVAL 1643 MINUTE,@seed_time - INTERVAL 1643 MINUTE),
  (72,33,'ERRAND','DIRECT_ACCEPT','拿一箱空玻璃瓶做社团花器','小号玻璃罐带纸隔板，一箱六个。最好有车筐，我到食堂门口和你一起开箱。','浦口','快递站','食堂南门',@seed_time + INTERVAL 77 HOUR,@seed_time + INTERVAL 101 HOUR,'ONLINE',10,NULL,'当面核对六个玻璃罐，没有碎裂。',0,'OPEN',@seed_time - INTERVAL 1782 MINUTE,@seed_time - INTERVAL 1782 MINUTE),
  (73,5,'TUTORING','DIRECT_ACCEPT','谁能教我给采访音频批量改名','按日期和受访者代号排，想先在几段测试录音上跑一遍。电脑是 Windows，可以交换讲一下相机的设置。','仙林','校报编辑室',NULL,@seed_time + INTERVAL 105 HOUR,@seed_time + INTERVAL 129 HOUR,'FREE',NULL,NULL,'演示批量改名和还原两步。',0,'OPEN',@seed_time - INTERVAL 1848 MINUTE,@seed_time - INTERVAL 1848 MINUTE),
  (74,11,'AGENCY','APPLICATION','替足球队点一下训练背心的号码','刚洗完两袋背心，周末分队前要知道哪些号码重了。借用表在架子上，照着圈出来就好。','鼓楼','运动场器材室',NULL,@seed_time + INTERVAL 63 HOUR,@seed_time + INTERVAL 87 HOUR,'ONLINE',18,NULL,'列出两种颜色各自的数量和重复号码。',0,'OPEN',@seed_time - INTERVAL 1964 MINUTE,@seed_time - INTERVAL 1964 MINUTE),
  (75,19,'AGENCY','APPLICATION','周末早起的同学一起数十分钟水鸟','我负责看望远镜，想请另一人用纸笔记正字。没认过鸟也可以，我会把看到的名字念出来。','仙林','湖边木栈道入口',NULL,@seed_time + INTERVAL 99 HOUR,@seed_time + INTERVAL 123 HOUR,'FREE',NULL,NULL,'记录开始结束时间和每种鸟的数量。',0,'OPEN',@seed_time - INTERVAL 2093 MINUTE,@seed_time - INTERVAL 2093 MINUTE),
  (76,25,'ERRAND','DIRECT_ACCEPT','纸星图打好了，找人带一沓回来','一共二十张，旁边有两个长尾夹也一起带上。不要卷筒，我们要平铺在桌子上用。','仙林','图书馆打印区','天文楼门厅',@seed_time + INTERVAL 154 HOUR,@seed_time + INTERVAL 178 HOUR,'ONLINE',9,NULL,'数齐二十张和两个夹子，交到天文社值班桌。',0,'OPEN',@seed_time - INTERVAL 2359 MINUTE,@seed_time - INTERVAL 2359 MINUTE);

INSERT INTO tasks(id,requester_id,provider_id,category,matching_mode,title,description,campus,location,deadline,delivery_deadline,reward_type,reward_amount,reward_description,completion_standard,status,created_at,accepted_at,completed_at,cancelled_at,cancellation_reason,updated_at) VALUES
  (77,2,5,'AGENCY','DIRECT_ACCEPT','拍下旧书扉页上的手写题词','读书会要做投影片。只取中间两行题词，落款和日期都避开，按书号发我。','仙林','图书馆',@seed_time - INTERVAL 180 HOUR,@seed_time - INTERVAL 156 HOUR,'ONLINE',20,NULL,'四张图片按书号命名，不含签名和日期。','COMPLETED',@seed_time - INTERVAL 192 HOUR,@seed_time - INTERVAL 190 HOUR,@seed_time - INTERVAL 184 HOUR,NULL,NULL,@seed_time - INTERVAL 184 HOUR),
  (78,3,2,'AGENCY','DIRECT_ACCEPT','试读一遍工具箱借用指南','想找个没用过烙铁的人看看图例。请对照实物找出三个工具，说说哪张图最难认。','仙林','电子社活动室',@seed_time - INTERVAL 270 HOUR,@seed_time - INTERVAL 246 HOUR,'FREE',NULL,NULL,'指出三件工具对应的位置，并记录难认的图例。','COMPLETED',@seed_time - INTERVAL 282 HOUR,@seed_time - INTERVAL 280 HOUR,@seed_time - INTERVAL 274 HOUR,NULL,NULL,@seed_time - INTERVAL 274 HOUR),
  (79,31,33,'AGENCY','DIRECT_ACCEPT','核一遍演出节目单的曲序','临时换过一首歌，麻烦把门口贴的版本和现场顺序对一遍，告诉我需要换的两行。','浦口','艺术楼',@seed_time - INTERVAL 146 HOUR,@seed_time - INTERVAL 122 HOUR,'ONLINE',14,NULL,'逐行核对并写明需要对调的两首曲目。','COMPLETED',@seed_time - INTERVAL 158 HOUR,@seed_time - INTERVAL 156 HOUR,@seed_time - INTERVAL 150 HOUR,NULL,NULL,@seed_time - INTERVAL 150 HOUR),
  (80,34,32,'AGENCY','DIRECT_ACCEPT','桌牌底座试装','带三种厚度的卡纸试插，轻推桌面，看哪一种能立住。','苏州','创客空间',@seed_time - INTERVAL 200 HOUR,@seed_time - INTERVAL 176 HOUR,'ONLINE',16,NULL,'记录三种卡纸轻推后的状态。','COMPLETED',@seed_time - INTERVAL 212 HOUR,@seed_time - INTERVAL 210 HOUR,@seed_time - INTERVAL 204 HOUR,NULL,NULL,@seed_time - INTERVAL 204 HOUR),
  (81,5,9,'AGENCY','DIRECT_ACCEPT','给运动会沿途的机位做步行计时','想知道跑完接力赶不赶得上跳高，帮忙从终点绕开跑道走到沙坑，反馈路线和分钟数。','仙林','田径场',@seed_time - INTERVAL 309 HOUR,@seed_time - INTERVAL 285 HOUR,'ONLINE',18,NULL,'提供从接力终点到沙坑的实测耗时和可走路线。','COMPLETED',@seed_time - INTERVAL 321 HOUR,@seed_time - INTERVAL 319 HOUR,@seed_time - INTERVAL 313 HOUR,NULL,NULL,@seed_time - INTERVAL 313 HOUR),
  (82,9,3,'AGENCY','DIRECT_ACCEPT','帮我辨认一下车灯的充电线','两条线都能插上但只有一条有指示灯，想核对型号并贴上标签。','仙林','车协工具柜',@seed_time - INTERVAL 448 HOUR,@seed_time - INTERVAL 424 HOUR,'OFFLINE',NULL,'一杯热可可。','标记能正常给车灯充电的线并放回工具柜。','COMPLETED',@seed_time - INTERVAL 460 HOUR,@seed_time - INTERVAL 458 HOUR,@seed_time - INTERVAL 452 HOUR,NULL,NULL,@seed_time - INTERVAL 452 HOUR),
  (83,4,21,'AGENCY','DIRECT_ACCEPT','排一下展示桌的动线','有三张长桌和一扇向外开的门。请按现场尺寸摆一次，给我留一张桌椅位置草图。','鼓楼','报告厅',@seed_time - INTERVAL 147 HOUR,@seed_time - INTERVAL 123 HOUR,'ONLINE',15,NULL,'按实测尺寸画出三张桌子和出入口。','COMPLETED',@seed_time - INTERVAL 159 HOUR,@seed_time - INTERVAL 157 HOUR,@seed_time - INTERVAL 151 HOUR,NULL,NULL,@seed_time - INTERVAL 151 HOUR),
  (84,10,2,'AGENCY','DIRECT_ACCEPT','给捐来的书补分类签','今天送来一箱散文和短篇集，请按书脊的小圆点分两摞，数清各自本数。','仙林','读书会活动室',@seed_time - INTERVAL 238 HOUR,@seed_time - INTERVAL 214 HOUR,'ONLINE',12,NULL,'提交两类图书的本数和未分类情况。','COMPLETED',@seed_time - INTERVAL 250 HOUR,@seed_time - INTERVAL 248 HOUR,@seed_time - INTERVAL 242 HOUR,NULL,NULL,@seed_time - INTERVAL 242 HOUR),
  (85,22,13,'AGENCY','DIRECT_ACCEPT','检查键盘试轴板的四个空位','有两颗轴不回弹，另两颗敲起来没声，想确认要换几颗，再把好的装回去。','仙林','电子楼',@seed_time - INTERVAL 79 HOUR,@seed_time - INTERVAL 55 HOUR,'ONLINE',19,NULL,'检查四个空位并标记需要换的轴。','COMPLETED',@seed_time - INTERVAL 91 HOUR,@seed_time - INTERVAL 89 HOUR,@seed_time - INTERVAL 83 HOUR,NULL,NULL,@seed_time - INTERVAL 83 HOUR),
  (86,12,10,'AGENCY','DIRECT_ACCEPT','帮忙核一下旧书摊剩余的书签','按四种花色分开，缺的告诉我，我去补印。','仙林','西连廊',@seed_time - INTERVAL 62 HOUR,@seed_time - INTERVAL 38 HOUR,'FREE',NULL,NULL,'报出四个花色的余量。','COMPLETED',@seed_time - INTERVAL 74 HOUR,@seed_time - INTERVAL 72 HOUR,@seed_time - INTERVAL 66 HOUR,NULL,NULL,@seed_time - INTERVAL 66 HOUR),
  (87,33,31,'AGENCY','DIRECT_ACCEPT','帮我给食堂采访断句','有一段三分钟的录音，不需要转写，想请你听一下在哪几个地方切开比较自然。','浦口','学生食堂',@seed_time - INTERVAL 241 HOUR,@seed_time - INTERVAL 217 HOUR,'ONLINE',22,NULL,'给出至少两个适合断句的时间点。','COMPLETED',@seed_time - INTERVAL 253 HOUR,@seed_time - INTERVAL 251 HOUR,@seed_time - INTERVAL 245 HOUR,NULL,NULL,@seed_time - INTERVAL 245 HOUR),
  (88,32,34,'AGENCY','DIRECT_ACCEPT','给社团跑步签到表补一张路线草图','从集合点沿场地边缘走到存包柜，标出转弯和上楼的位置。','苏州','体育馆',@seed_time - INTERVAL 522 HOUR,@seed_time - INTERVAL 498 HOUR,'ONLINE',8,NULL,'在草图中标出转弯处、楼梯和柜子位置。','COMPLETED',@seed_time - INTERVAL 534 HOUR,@seed_time - INTERVAL 532 HOUR,@seed_time - INTERVAL 526 HOUR,NULL,NULL,@seed_time - INTERVAL 526 HOUR),
  (89,17,3,'TUTORING','DIRECT_ACCEPT','带我跑一遍旧电脑的内存检查','机器最近开会时总卡住，请陪我看看资源占用，教我区分常驻进程和临时程序。','仙林','计算机楼',@seed_time - INTERVAL 120 HOUR,@seed_time - INTERVAL 96 HOUR,'ONLINE',25,NULL,'演示查看内存占用和启动项。','COMPLETED',@seed_time - INTERVAL 132 HOUR,@seed_time - INTERVAL 130 HOUR,@seed_time - INTERVAL 124 HOUR,NULL,NULL,@seed_time - INTERVAL 124 HOUR),
  (90,18,4,'AGENCY','DIRECT_ACCEPT','核对访谈录音的文件名','录音按日期和场次分文件夹，麻烦对一下编号表，有跳号就单独告诉我。','鼓楼','社区活动室',@seed_time - INTERVAL 193 HOUR,@seed_time - INTERVAL 169 HOUR,'ONLINE',10,NULL,'对照编号表逐项核查，列出缺号。','COMPLETED',@seed_time - INTERVAL 205 HOUR,@seed_time - INTERVAL 203 HOUR,@seed_time - INTERVAL 197 HOUR,NULL,NULL,@seed_time - INTERVAL 197 HOUR),
  (91,2,12,'AGENCY','DIRECT_ACCEPT','给读书会还一盒印章','把柜子里的六枚章和印泥放到借用处，发我登记时间就好。','仙林','图书馆',@seed_time - INTERVAL 14 HOUR,@seed_time + INTERVAL 10 HOUR,'ONLINE',10,NULL,'归还六枚章和印泥并告知登记位置。','COMPLETED',@seed_time - INTERVAL 26 HOUR,@seed_time - INTERVAL 24 HOUR,@seed_time - INTERVAL 18 HOUR,NULL,NULL,@seed_time - INTERVAL 18 HOUR),
  (92,2,9,'AGENCY','DIRECT_ACCEPT','帮忙把借来的书车推回去','活动室门口有两辆空书车，车把上贴着西馆的字条。请从无障碍坡道推到服务台。','仙林','图书馆',@seed_time - INTERVAL 6 HOUR,@seed_time + INTERVAL 18 HOUR,'ONLINE',12,NULL,'两辆书车均归还并登记。','IN_PROGRESS',@seed_time - INTERVAL 18 HOUR,@seed_time - INTERVAL 16 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 3 HOUR),
  (93,5,3,'AGENCY','DIRECT_ACCEPT','借一根接投影仪的转接线','排练电脑只有小接口，请帮忙借一根转接线，交给门口签到的同学。','仙林','编辑室',@seed_time - INTERVAL 55 HOUR,@seed_time - INTERVAL 31 HOUR,'ONLINE',18,NULL,'当场试投一页幻灯片。','CANCELLED',@seed_time - INTERVAL 67 HOUR,@seed_time - INTERVAL 65 HOUR,NULL,@seed_time - INTERVAL 55 HOUR,'MUTUAL_RELEASE',@seed_time - INTERVAL 55 HOUR),
  (94,3,17,'AGENCY','DIRECT_ACCEPT','整理借用工具的归还记录','请把这周归还的工具按编号列出，少配件的另标一栏。','仙林','电子社',@seed_time - INTERVAL 17 HOUR,@seed_time + INTERVAL 19 HOUR,'ONLINE',16,NULL,'写明各工具编号和缺件情况。','IN_PROGRESS',@seed_time - INTERVAL 29 HOUR,@seed_time - INTERVAL 27 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 5 HOUR),
  (95,31,33,'AGENCY','DIRECT_ACCEPT','清点小剧场的备用话筒','试开每支话筒，按编号列出能正常使用的和需要换电池的。','浦口','艺术楼',@seed_time - INTERVAL 34 HOUR,@seed_time + INTERVAL 20 HOUR,'ONLINE',12,NULL,'交一份带编号的清单。','PENDING_CONFIRMATION',@seed_time - INTERVAL 46 HOUR,@seed_time - INTERVAL 44 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 2 HOUR),
  (96,34,32,'AGENCY','DIRECT_ACCEPT','装一组社团报名桌牌','卡纸和底座放在前台，按教室号从小到大摆好，教室临时调整会提前说。','苏州','公共教学楼',@seed_time - INTERVAL 22 HOUR,@seed_time + INTERVAL 34 HOUR,'ONLINE',10,NULL,'四块桌牌分别对应新教室号。','IN_PROGRESS',@seed_time - INTERVAL 34 HOUR,@seed_time - INTERVAL 32 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 6 HOUR),
  (97,21,4,'AGENCY','DIRECT_ACCEPT','核对模型板材的取货单','板材按厚度分袋，麻烦到店面核对袋子标签。','鼓楼','建筑馆',@seed_time - INTERVAL 27 HOUR,@seed_time - INTERVAL 3 HOUR,'ONLINE',12,NULL,'列出三袋的厚度和数量。','IN_PROGRESS',@seed_time - INTERVAL 39 HOUR,@seed_time - INTERVAL 37 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 37 HOUR),
  (98,33,NULL,'AGENCY','DIRECT_ACCEPT','找人帮我把拍摄用的背景布卷起来','布比较宽，一个人卷会歪，想找同学帮忙扶住另一头。','浦口','学生食堂',@seed_time - INTERVAL 59 HOUR,@seed_time - INTERVAL 35 HOUR,'ONLINE',8,NULL,'两块布卷好，套上防尘袋。','CANCELLED',@seed_time - INTERVAL 71 HOUR,NULL,NULL,@seed_time - INTERVAL 59 HOUR,'RECRUITMENT_TIMEOUT',@seed_time - INTERVAL 59 HOUR),
  (99,12,2,'AGENCY','DIRECT_ACCEPT','给交换摊核对展板编号','借用表有两页，每块板背面有标签。按编号核对后把没找到的单独列出来。','仙林','学生活动中心',@seed_time - INTERVAL 11 HOUR,@seed_time + INTERVAL 13 HOUR,'FREE',NULL,NULL,'交一份实物编号和借用表的对照记录。','IN_PROGRESS',@seed_time - INTERVAL 23 HOUR,@seed_time - INTERVAL 21 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 8 HOUR),
  (100,9,13,'AGENCY','DIRECT_ACCEPT','帮我把打气筒的软管换好','接头开裂了，新的软管放在工具盒顶层，想请会换的同学帮忙装一下。','仙林','车棚',@seed_time - INTERVAL 33 HOUR,@seed_time + INTERVAL 15 HOUR,'ONLINE',14,NULL,'换好后试打一次气。','IN_PROGRESS',@seed_time - INTERVAL 45 HOUR,@seed_time - INTERVAL 43 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 14 HOUR);

INSERT INTO task_drafts(id,requester_id,category,matching_mode,title,description,campus,location) VALUES
  (5,6,'AGENCY','APPLICATION','给物理楼的周转箱做借还标签','还差两种箱子的尺寸，等实验课结束量完再发。','仙林','物理楼大厅'),
  (6,2,'ERRAND','DIRECT_ACCEPT','闭摊后把读书会剩下的书送回资料室','箱数要等读书会结束才知道。书袋要分开，馆藏和可继续交换的各装一袋。','仙林','图书馆西连廊');

INSERT INTO task_drafts(id,requester_id,category,matching_mode,title,description,campus,location) VALUES
  (7,3,'AGENCY','APPLICATION','修理角要借一套六角扳手','等社长确认工具箱里缺的是哪两种规格。','仙林','电子楼'),
  (8,31,'AGENCY','APPLICATION','还唱片清洁套装','周三先问一下听音室开不开门。','浦口','排练厅'),
  (9,34,'AGENCY','APPLICATION','做一套给展台用的夹子','木料还有一点，打算看看能不能一起做完。','苏州','创客空间'),
  (10,2,'AGENCY','APPLICATION','再试一遍窗边那排插座','台灯和充电头都带，和上次的平面图对一下。','仙林','图书馆'),
  (11,5,'AGENCY','APPLICATION','给招新推文的照片选横版','问过队里再决定留哪几张。','仙林','编辑室');

INSERT INTO task_applications(id,task_id,applicant_id,message,status,created_at,handled_at) VALUES
  (1,2,4,'我下午办场地报销也要去这个窗口，可以把两间房号分别记下。','ACCEPTED',@seed_time - INTERVAL 71 HOUR,@seed_time - INTERVAL 70 HOUR),
  (2,4,6,'有车筐能平放两包节目单，我下课后从南门过去。','ACCEPTED',@seed_time - INTERVAL 127 HOUR,@seed_time - INTERVAL 126 HOUR),
  (3,8,21,'建筑馆评图前经常要缩印。可以带两张纸试下最小字号和行距。','PENDING',@seed_time - INTERVAL 8 HOUR,NULL),
  (4,8,5,'我给戏剧社做过节目单，刚好有一张 A5 的旧样，可以放在一起比对。','PENDING',@seed_time - INTERVAL 3 HOUR,NULL),
  (5,8,10,'下午要看交换摊，没法赶上试印了，下次海报校对再叫我。','WITHDRAWN',@seed_time - INTERVAL 9 HOUR,@seed_time - INTERVAL 5 HOUR),
  (6,13,3,'有空去电子楼，能分清常用的视频接口和两种 USB 转接头。','PENDING',@seed_time - INTERVAL 3 HOUR,NULL);

INSERT INTO task_applications(id,task_id,applicant_id,message,status,created_at) VALUES
  (7,52,34,'我用过把图例统一放在画布外面的办法，下课带个例子给你看。','PENDING',@seed_time - INTERVAL 22 MINUTE),
  (8,54,19,'我有一支长焦，站在场边也能拍清球上的字。','PENDING',@seed_time - INTERVAL 101 MINUTE),
  (9,54,9,'可以拍完当场导一版，你带个读卡器就好。','PENDING',@seed_time - INTERVAL 77 MINUTE),
  (10,54,2,'我能带三脚架，想顺便试一下连拍。','PENDING',@seed_time - INTERVAL 32 MINUTE),
  (11,56,2,'读书会最近刚拍过好几本，白纸当参照就行，我演示给你看。','PENDING',@seed_time - INTERVAL 192 MINUTE),
  (12,58,31,'今晚在二楼吃饭，拍的时候我把袖子挽起来。','PENDING',@seed_time - INTERVAL 77 MINUTE),
  (13,61,17,'我以前也有这个问题，能帮你从侧面拍一小段慢动作。','PENDING',@seed_time - INTERVAL 188 MINUTE),
  (14,62,14,'我下午在隔壁教室，可以过去。','PENDING',@seed_time - INTERVAL 90 MINUTE),
  (15,62,4,'上次给商品展示补过光，我还有一块小反光板。','PENDING',@seed_time - INTERVAL 76 MINUTE),
  (16,64,33,'我带一副监听耳机来，可以对照你的试。','PENDING',@seed_time - INTERVAL 188 MINUTE),
  (17,66,6,'有一块能按分圈的表，我帮你们记。','PENDING',@seed_time - INTERVAL 560 MINUTE),
  (18,68,34,'六分半没问题，周六或者周日都行。','PENDING',@seed_time - INTERVAL 730 MINUTE),
  (19,70,9,'车筐正好能放两捆书，我还带一条松紧带。','PENDING',@seed_time - INTERVAL 155 MINUTE),
  (20,71,7,'那边上午有合唱团，我下午陪你去听一下。','PENDING',@seed_time - INTERVAL 900 MINUTE),
  (21,74,18,'器材室离我挺近，我可以带夹板过去。','PENDING',@seed_time - INTERVAL 690 MINUTE),
  (22,75,12,'我平时也从木栈道散步过去，想跟着认认鸟。','PENDING',@seed_time - INTERVAL 389 MINUTE);

INSERT INTO completion_proofs(id,delivery_deadline,task_id,submitter_id,description,submitted_at) VALUES
  (1,(SELECT delivery_deadline FROM tasks WHERE id=1),1,3,'六张展签按编号核过了，连同牛皮纸袋交给了逸夫楼连廊值班的同学。附件是当面勾好的交接清单。',@seed_time - INTERVAL 149 HOUR),
  (2,(SELECT delivery_deadline FROM tasks WHERE id=2),2,4,'窗口给了我一张回执，只列出一间教室。另一间当时口头说在登记，我没拿到第二张回执。',@seed_time - INTERVAL 65 HOUR),
  (3,(SELECT delivery_deadline FROM tasks WHERE id=10),10,3,'三本散文集都在登记本上打了勾。读书会的同学把它们放在预订书箱里，没有混进自由交换箱。',@seed_time - INTERVAL 2 HOUR);
INSERT INTO completion_proof_files(proof_id,file_id,sort_order) VALUES(1,30,0);
INSERT INTO task_disputes(id,task_id,initiator_id,initiator_role,reason,status,
                          ruling,ruling_note,handler_id,created_at,handled_at) VALUES
  (1,2,3,'REQUESTER','借用单有两间教室，回执上只有 204。想请值班员核对 206 是否录入；如果没有，我们得换一间做分组装配。','OPEN',NULL,NULL,NULL,@seed_time - INTERVAL 63 HOUR,NULL),
  (2,4,5,'REQUESTER','彩排结束时侧门没有收到节目单。印店确认两包已经取走，场务只能临时用手机稿报幕。','RESOLVED','PROVIDER_BREACH','核对印店取件记录与侧门交接表后，确认未在约定时间送达，两包节目单由社团次日取回。',1,@seed_time - INTERVAL 117 HOUR,@seed_time - INTERVAL 103 HOUR);
INSERT INTO task_dispute_files(dispute_id,file_id,uploader_id,note) VALUES(1,31,3,'借用联写有 204 和 206，请与窗口回执核对。');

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
VALUES (1,1,2,3,'PROVIDER',5,'展签最怕对折，梁帆特地借了块硬板夹着送。六张的编号也逐个核过，省了我们布展时再拆袋找。',@seed_time - INTERVAL 145 HOUR);

INSERT INTO completion_proofs(id,task_id,submitter_id,delivery_deadline,description,submitted_at,rejected_at,reject_reason) VALUES
  (4,77,5,@seed_time - INTERVAL 156 HOUR,'四本书的题词分别存好了，落款已经裁掉。',@seed_time - INTERVAL 186 HOUR,NULL,NULL),
  (5,78,2,@seed_time - INTERVAL 246 HOUR,'找到镊子、斜口钳和吸锡器，第三张图看着像笔，已经标出来了。',@seed_time - INTERVAL 276 HOUR,NULL,NULL),
  (6,79,33,@seed_time - INTERVAL 122 HOUR,'第四首和第五首顺序换过，其他乐曲名和海报一致。',@seed_time - INTERVAL 152 HOUR,NULL,NULL),
  (7,80,32,@seed_time - INTERVAL 176 HOUR,'薄纸会倒，另外两种都能立稳，已放样品在工具柜旁。',@seed_time - INTERVAL 206 HOUR,NULL,NULL),
  (8,81,9,@seed_time - INTERVAL 285 HOUR,'走看台外侧七分钟，穿过中间围栏的口子封起来了。',@seed_time - INTERVAL 315 HOUR,NULL,NULL),
  (9,82,3,@seed_time - INTERVAL 424 HOUR,'已按说明书核对接口，车灯线贴了蓝色纸条。',@seed_time - INTERVAL 454 HOUR,NULL,NULL),
  (10,83,21,@seed_time - INTERVAL 123 HOUR,'门边的桌子转了九十度，排队的人从左边进，草图已交。',@seed_time - INTERVAL 153 HOUR,NULL,NULL),
  (11,84,2,@seed_time - INTERVAL 214 HOUR,'蓝点十一，黄点八。另有一本没有圆点的放在登记本旁边。',@seed_time - INTERVAL 244 HOUR,NULL,NULL),
  (12,85,13,@seed_time - INTERVAL 55 HOUR,'换了两个卡住的，另外两颗是静音轴，已复位。',@seed_time - INTERVAL 85 HOUR,NULL,NULL),
  (13,86,10,@seed_time - INTERVAL 38 HOUR,'一号剩五张，二号用完了，另外两种各十二张。',@seed_time - INTERVAL 68 HOUR,NULL,NULL),
  (14,87,31,@seed_time - INTERVAL 217 HOUR,'在第十八秒、五十四秒和第二分钟末标了三个切口，音频还给你了。',@seed_time - INTERVAL 247 HOUR,NULL,NULL),
  (15,88,34,@seed_time - INTERVAL 498 HOUR,'两处转弯和楼梯都画好了，附了存包柜的排号。',@seed_time - INTERVAL 528 HOUR,NULL,NULL),
  (16,89,3,@seed_time - INTERVAL 96 HOUR,'演示了按内存排序和查看启动项，找到了一个反复启动的同步工具。',@seed_time - INTERVAL 126 HOUR,NULL,NULL),
  (17,90,4,@seed_time - INTERVAL 169 HOUR,'按时间排完，一共十二段，已经发了编号表。',@seed_time - INTERVAL 199 HOUR,NULL,NULL),
  (18,91,12,@seed_time + INTERVAL 10 HOUR,'六枚印章和一盒印泥都已交回，登记在下午第二行。',@seed_time - INTERVAL 20 HOUR,NULL,NULL),
  (19,94,17,@seed_time + INTERVAL 7 HOUR,'周一到周五共归还九件，已在登记本上勾选。',@seed_time - INTERVAL 8 HOUR,@seed_time - INTERVAL 5 HOUR,'还缺工具编号，尤其是没有配套批头的两盒。'),
  (20,95,33,@seed_time - INTERVAL 10 HOUR,'三支能用，两支要换电池。',@seed_time - INTERVAL 13 HOUR,@seed_time - INTERVAL 4 HOUR,'麻烦标上编号，方便下一场音响组来换电池。'),
  (21,95,33,@seed_time + INTERVAL 20 HOUR,'一、三、四号正常。二号和五号电量不足，已贴纸条分开放。',@seed_time - INTERVAL 2 HOUR,NULL,NULL);
INSERT INTO task_negotiations(id,task_id,initiator_id,reason,status,created_at,expires_at,handler_id,handled_at,rejection_reason) VALUES
  (1,92,9,'车棚这边临时要等师傅修锁，赶不上服务台下班了，能否另找人？','PENDING',@seed_time - INTERVAL 3 HOUR,@seed_time + INTERVAL 21 HOUR,NULL,NULL,NULL),
  (2,93,5,'教室换到楼下，那里有无线投屏，不用借线了。','ACCEPTED',@seed_time - INTERVAL 56 HOUR,@seed_time - INTERVAL 32 HOUR,3,@seed_time - INTERVAL 55 HOUR,NULL),
  (3,99,2,'两块展板借给别的社团了，今天可能没办法核齐。','REJECTED',@seed_time - INTERVAL 10 HOUR,@seed_time + INTERVAL 14 HOUR,12,@seed_time - INTERVAL 8 HOUR,'已联系对方把板子送回，按原计划核对就可以。'),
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
  (92,9,'NEGOTIATION_REQUESTED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 3 HOUR,'车棚这边临时要等师傅修锁，赶不上服务台下班了，能否另找人？',1,NULL,NULL),
  (93,5,'NEGOTIATION_REQUESTED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 56 HOUR,'教室换到楼下，那里有无线投屏，不用借线了。',2,NULL,NULL),
  (93,3,'NEGOTIATION_ACCEPTED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 55 HOUR,NULL,2,NULL,NULL),
  (99,2,'NEGOTIATION_REQUESTED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 10 HOUR,'两块展板借给别的社团了，今天可能没办法核齐。',3,NULL,NULL),
  (99,12,'NEGOTIATION_REJECTED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 8 HOUR,'已联系对方把板子送回，按原计划核对就可以。',3,NULL,NULL),
  (100,13,'NEGOTIATION_REQUESTED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 16 HOUR,'工具盒里没有找到匹配的扳手。',4,NULL,NULL),
  (100,13,'NEGOTIATION_WITHDRAWN','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 14 HOUR,NULL,4,NULL,NULL),
  (93,3,'CANCELLED','IN_PROGRESS','CANCELLED',@seed_time - INTERVAL 55 HOUR,'双方协商解除',NULL,NULL,NULL),
  (98,NULL,'CANCELLED','OPEN','CANCELLED',@seed_time - INTERVAL 59 HOUR,'招募到期',NULL,NULL,NULL),
  (96,34,'EXTENDED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 6 HOUR,'等教室号最终确定再摆桌牌。',NULL,@seed_time + INTERVAL 2 HOUR,@seed_time + INTERVAL 34 HOUR),
  (94,17,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 8 HOUR,NULL,NULL,NULL,NULL),
  (94,3,'COMPLETION_REJECTED','PENDING_CONFIRMATION','IN_PROGRESS',@seed_time - INTERVAL 5 HOUR,'还缺工具编号，尤其是没有配套批头的两盒。',NULL,@seed_time + INTERVAL 7 HOUR,@seed_time + INTERVAL 19 HOUR),
  (95,33,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 13 HOUR,NULL,NULL,NULL,NULL),
  (95,31,'COMPLETION_REJECTED','PENDING_CONFIRMATION','IN_PROGRESS',@seed_time - INTERVAL 4 HOUR,'麻烦标上编号，方便下一场音响组来换电池。',NULL,@seed_time - INTERVAL 10 HOUR,@seed_time + INTERVAL 20 HOUR),
  (95,33,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 2 HOUR,NULL,NULL,NULL,NULL);
INSERT INTO reviews(id,task_id,reviewer_id,reviewee_id,reviewee_role,rating,comment,created_at) VALUES
  (2,77,2,5,'PROVIDER',5,'照片放到教室大屏上还是很清楚，连蓝黑墨水的颜色都留住了。',@seed_time - INTERVAL 183 HOUR),
  (3,77,5,2,'REQUESTER',5,'提前夹好了纸条，翻到对应的页就能拍。',@seed_time - INTERVAL 182 HOUR),
  (4,78,3,2,'PROVIDER',5,'以前从没想到有人会把吸锡器认成圆珠笔，换图后大家都看懂了。',@seed_time - INTERVAL 273 HOUR),
  (5,78,2,3,'REQUESTER',4,'柜子有点难找，到了以后讲得很仔细。',@seed_time - INTERVAL 272 HOUR),
  (6,79,31,33,'PROVIDER',4,'曲序核对得准，最后一首的英文大小写我自己改了。',@seed_time - INTERVAL 149 HOUR),
  (7,79,33,31,'REQUESTER',5,'两版都写了时间，没拿错。',@seed_time - INTERVAL 148 HOUR),
  (8,80,34,32,'PROVIDER',5,'还带了一张对折的纸，发现薄纸也能用了。',@seed_time - INTERVAL 203 HOUR),
  (9,81,5,9,'PROVIDER',5,'按这个时间排班，两个项目都拍到了。',@seed_time - INTERVAL 312 HOUR),
  (10,81,9,5,'REQUESTER',5,'地图上圈了要避开的区域，很好懂。',@seed_time - INTERVAL 311 HOUR),
  (11,82,9,3,'PROVIDER',5,'顺手帮我收好了线，柜门现在终于能关严。',@seed_time - INTERVAL 451 HOUR),
  (12,82,3,9,'REQUESTER',5,'接头和说明书装在一起，省了不少事。',@seed_time - INTERVAL 450 HOUR),
  (13,83,4,21,'PROVIDER',3,'摆完能走通，草图上有两张桌子的尺寸写反了，核对后才敢搬。',@seed_time - INTERVAL 150 HOUR),
  (14,83,21,4,'REQUESTER',4,'场地能提前进，量尺寸比较方便。',@seed_time - INTERVAL 149 HOUR),
  (15,84,10,2,'PROVIDER',5,'连没贴签的那本也单独包了，第二天很快找到了捐书人。',@seed_time - INTERVAL 241 HOUR),
  (16,84,2,10,'REQUESTER',5,'说明写得清楚，还准备了备用贴纸。',@seed_time - INTERVAL 240 HOUR),
  (17,85,22,13,'PROVIDER',5,'没把静音轴当坏的拆走，讲解也有耐心。',@seed_time - INTERVAL 82 HOUR),
  (18,86,12,10,'PROVIDER',4,'很快报了数，后来从书里又翻出一张二号。',@seed_time - INTERVAL 65 HOUR),
  (19,86,10,12,'REQUESTER',5,'提前分了四个空袋子，很方便。',@seed_time - INTERVAL 64 HOUR),
  (20,87,33,31,'PROVIDER',5,'切掉换气以后顺耳多了，谢谢！',@seed_time - INTERVAL 244 HOUR),
  (21,87,31,33,'REQUESTER',5,'提前标出了不能删掉的地方，很省时间。',@seed_time - INTERVAL 243 HOUR),
  (22,88,32,34,'PROVIDER',4,'画得清楚，发得稍晚，赶在集合前用上了。',@seed_time - INTERVAL 525 HOUR),
  (23,89,17,3,'PROVIDER',5,'没催我换配件，还让我自己再走了一遍。',@seed_time - INTERVAL 123 HOUR),
  (24,89,3,17,'REQUESTER',5,'问题出现的时间都记着，定位很快。',@seed_time - INTERVAL 122 HOUR),
  (25,90,18,4,'PROVIDER',2,'漏报了中间跳过的两个编号，回去重新核了一遍。',@seed_time - INTERVAL 196 HOUR);

INSERT INTO content_review_tickets(target_type,target_id,author_id,text_snapshot,hit_reason,created_at)
SELECT 'TASK',id,requester_id,JSON_OBJECT('title',title,'description',description,'termsVersion',terms_version),'签到',created_at FROM tasks
WHERE status='PENDING_REVIEW';
INSERT INTO content_review_tickets(target_type,target_id,author_id,text_snapshot,hit_reason,created_at)
SELECT 'POST',p.id,p.author_id,JSON_OBJECT('title',p.title,'content',p.content,'tags',
       (SELECT JSON_ARRAYAGG(tag) FROM post_tags WHERE post_id=p.id)),'签到',p.created_at
FROM posts p WHERE p.status='PENDING_REVIEW';
INSERT INTO content_review_tickets(target_type,target_id,author_id,text_snapshot,hit_reason,status,handler_id,
                                   decision_note,created_at,handled_at)
SELECT 'TASK',id,requester_id,JSON_OBJECT('title',title,'description',description,'termsVersion',terms_version),'签到','REJECTED',1,'讲座需本人现场登记，不能替缺席成员签到。',created_at,updated_at
FROM tasks WHERE id=7;

INSERT INTO conversations(id,user_a_id,user_b_id,created_at) VALUES
  (1,2,3,@seed_time - INTERVAL 151 HOUR),(2,3,4,@seed_time - INTERVAL 70 HOUR),
  (3,2,21,@seed_time - INTERVAL 8 HOUR),(4,3,17,@seed_time - INTERVAL 4 HOUR);
INSERT INTO messages(id,conversation_id,sender_id,type,content,file_id,context_type,context_id,created_at) VALUES
  (1,1,2,'TEXT','纸袋上写的是“展签二校”，边上那袋是待退的书。麻烦你看一下编号是不是从 01 到 06。',NULL,'TASK',1,@seed_time - INTERVAL 151 HOUR),
  (2,1,3,'IMAGE','展签交接的签收存根',32,NULL,NULL,@seed_time - INTERVAL 149 HOUR),
  (3,1,2,'TEXT','布展组收到啦，袋子里还有你垫的硬板。他们说下次把硬板放回服务台。',NULL,NULL,NULL,@seed_time - INTERVAL 148 HOUR),
  (4,2,3,'TEXT','这次是两间，204 装配、206 复查。窗口只给一张纸也没关系，只要纸上能看见两个房号。',NULL,'TASK',2,@seed_time - INTERVAL 69 HOUR),
  (5,2,4,'TEXT','我核对时发现只有 204，窗口刚交班。我把现有回执先提交给你，206 还需要值班员再查一次。',NULL,NULL,NULL,@seed_time - INTERVAL 65 HOUR),
  (6,2,3,'TEXT','好的，我把手上那张申请联附到争议记录里，这样值班员能一起核对。',NULL,NULL,NULL,@seed_time - INTERVAL 63 HOUR),
  (7,3,21,'TEXT','看见你说印到 A5 就挤在一起。请把上次印坏的那张也带来，我们先在纸上圈字，改起来会快一些。',NULL,'TASK',8,@seed_time - INTERVAL 7 HOUR),
  (8,3,2,'TEXT','留着呢，还有两种厚度的纸。你平时在哪台机器上试黑白稿？我提前问一下能不能用。',NULL,NULL,NULL,@seed_time - INTERVAL 5 HOUR),
  (9,3,21,'TEXT','讨论区旁的自助机就行。先看字距，最后再决定用哪种纸，我把放大镜带上。',NULL,NULL,NULL,@seed_time - INTERVAL 3 HOUR),
  (10,4,17,'TEXT','方便的话先把两台电脑的显示设置拍给自己留底。我们现场先用同一根线对比，避免换了太多东西。',NULL,'TASK',9,@seed_time - INTERVAL 3 HOUR),
  (11,4,3,'TEXT','收到，我已经借到同款转接头了。开放工位靠窗那排有两块屏幕，我在那儿等你。',NULL,NULL,NULL,@seed_time - INTERVAL 2 HOUR),
  (12,1,3,'TEXT','这次预订的三本书也都到了。摊主放在标了名字的纸箱，我刚把书名核对过，等你有空确认。',NULL,'TASK',10,@seed_time - INTERVAL 2 HOUR);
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
INSERT INTO messages(id,conversation_id,sender_id,type,content,context_type,context_id,created_at) VALUES
  (13,5,9,'TEXT','修锁师傅还没来，书车能晚一点还吗？','TASK',92,@seed_time - INTERVAL 187 MINUTE),
  (14,5,2,'TEXT','我问一下服务台，你现在在东门吗？',NULL,NULL,@seed_time - INTERVAL 182 MINUTE),
  (15,5,9,'TEXT','嗯，刚才说关门前肯定到不了。我在任务里提了解除，别耽误还车。',NULL,NULL,@seed_time - INTERVAL 175 MINUTE),
  (16,6,3,'TEXT','你那根会连击的线还留着吗，想借来给新社员做个演示。','POST',72,@seed_time - INTERVAL 2130 MINUTE),
  (17,6,13,'TEXT','留着，贴了红胶带，别跟好的混在一起。',NULL,NULL,@seed_time - INTERVAL 2125 MINUTE),
  (18,6,3,'TEXT','行，我拿一条新线跟你换。',NULL,NULL,@seed_time - INTERVAL 2118 MINUTE),
  (19,6,13,'TEXT','好，放工具箱最上面了。',NULL,NULL,@seed_time - INTERVAL 2109 MINUTE),
  (20,7,31,'TEXT','那两支快没电的是几号？','TASK',95,@seed_time - INTERVAL 248 MINUTE),
  (21,7,33,'TEXT','二和五，我再开一次确认下。',NULL,NULL,@seed_time - INTERVAL 243 MINUTE),
  (22,7,31,'TEXT','辛苦了，麻烦把编号补在任务里，明天换班的人直接看。',NULL,NULL,@seed_time - INTERVAL 236 MINUTE),
  (23,7,33,'TEXT','补完啦，电池也取出来了。',NULL,NULL,@seed_time - INTERVAL 227 MINUTE),
  (24,8,32,'TEXT','名单里四个教室有两个重号，桌牌先不装了？','TASK',96,@seed_time - INTERVAL 372 MINUTE),
  (25,8,34,'TEXT','先等等，老师说明天发新的，我把时间往后调了一天。',NULL,NULL,@seed_time - INTERVAL 367 MINUTE),
  (26,8,32,'TEXT','收到，我先把底座擦干净。',NULL,NULL,@seed_time - INTERVAL 360 MINUTE),
  (27,9,9,'TEXT','前面轮胎比较宽，你那副挡泥板大概多宽呀？','POST',57,@seed_time - INTERVAL 319 MINUTE),
  (28,9,13,'TEXT','等我找把尺子。',NULL,NULL,@seed_time - INTERVAL 314 MINUTE),
  (29,9,9,'TEXT','最宽那边七厘米多，你带车来试稳妥一点。',NULL,NULL,@seed_time - INTERVAL 307 MINUTE),
  (30,9,9,'TEXT','那我晚饭后去工具柜那边。',NULL,NULL,@seed_time - INTERVAL 298 MINUTE),
  (31,10,5,'TEXT','打印别忘了留出穿绳的孔，你上次那张差点把耳朵打穿了。','POST',51,@seed_time - INTERVAL 9 MINUTE),
  (32,10,2,'TEXT','好险，刚准备发给店里。',NULL,NULL,@seed_time - INTERVAL 6 MINUTE),
  (33,10,5,'TEXT','我给你留了两个透明的卡套，一并拿走吧。',NULL,NULL,@seed_time - INTERVAL 4 MINUTE),
  (34,11,10,'TEXT','记得你们上次摊位上有一摞译本，长日将尽还有吗？','POST',93,@seed_time - INTERVAL 413 MINUTE),
  (35,11,2,'TEXT','刚翻过登记本，只有一本平装的。',NULL,NULL,@seed_time - INTERVAL 408 MINUTE),
  (36,11,10,'TEXT','那我等下一次吧，不着急。',NULL,NULL,@seed_time - INTERVAL 401 MINUTE),
  (37,12,12,'TEXT','另一个社团的同学十分钟后就到。','TASK',99,@seed_time - INTERVAL 512 MINUTE),
  (38,12,2,'TEXT','那就好，先把门口这五块核完。',NULL,NULL,@seed_time - INTERVAL 507 MINUTE),
  (39,12,12,'TEXT','背面有一张旧标签，以最外面那层为准。',NULL,NULL,@seed_time - INTERVAL 500 MINUTE),
  (40,13,6,'TEXT','周日九点那场行不？我带一筐球。','POST',65,@seed_time - INTERVAL 380 MINUTE),
  (41,13,15,'TEXT','好，我提前去借拍子，西门见。',NULL,NULL,@seed_time - INTERVAL 375 MINUTE),
  (42,14,25,'TEXT','纸星图还差几张，可以匀五张卡纸吗？','POST',54,@seed_time - INTERVAL 47 MINUTE),
  (43,14,2,'TEXT','可以，白色和浅黄色都有。',NULL,NULL,@seed_time - INTERVAL 42 MINUTE),
  (44,14,25,'TEXT','白的就好，我顺便把上次的长尾夹带回来。',NULL,NULL,@seed_time - INTERVAL 35 MINUTE),
  (45,15,44,'TEXT','你好，手账要不要批量印？','POST',88,@seed_time - INTERVAL 1607 MINUTE),
  (46,15,2,'TEXT','谢谢，我们只用一本。',NULL,NULL,@seed_time - INTERVAL 1602 MINUTE),
  (47,15,44,'TEXT','整箱订有折扣，加个群每天都有报价。',NULL,NULL,@seed_time - INTERVAL 1595 MINUTE),
  (48,15,2,'TEXT','说了不需要，请别再发了。',NULL,NULL,@seed_time - INTERVAL 1586 MINUTE),
  (49,15,44,'TEXT','要不先看下这周的团购单？',NULL,NULL,@seed_time - INTERVAL 1575 MINUTE);

UPDATE conversations c SET last_message_id=(SELECT MAX(m.id) FROM messages m WHERE m.conversation_id=c.id),
  last_message_at=(SELECT MAX(m.created_at) FROM messages m WHERE m.conversation_id=c.id);
INSERT INTO conversation_participants(conversation_id,user_id,last_read_message_id,last_read_at)
SELECT m.conversation_id,s.user_id,m.id,m.created_at
FROM (SELECT 2 AS user_id,3 AS message_id UNION ALL SELECT 3,12 UNION ALL SELECT 3,6 UNION ALL SELECT 4,5
      UNION ALL SELECT 2,8 UNION ALL SELECT 21,9 UNION ALL SELECT 3,11 UNION ALL SELECT 17,10) s
JOIN messages m ON m.id=s.message_id;

INSERT INTO conversation_participants(conversation_id,user_id,last_read_message_id,last_read_at) VALUES
  (5,2,14,@seed_time - INTERVAL 182 MINUTE),
  (5,9,15,@seed_time - INTERVAL 175 MINUTE),
  (6,3,19,@seed_time - INTERVAL 2109 MINUTE),
  (6,13,19,@seed_time - INTERVAL 2109 MINUTE),
  (7,31,22,@seed_time - INTERVAL 236 MINUTE),
  (7,33,23,@seed_time - INTERVAL 227 MINUTE),
  (8,32,26,@seed_time - INTERVAL 360 MINUTE),
  (8,34,26,@seed_time - INTERVAL 360 MINUTE),
  (9,9,30,@seed_time - INTERVAL 298 MINUTE),
  (9,13,30,@seed_time - INTERVAL 298 MINUTE),
  (10,2,32,@seed_time - INTERVAL 6 MINUTE),
  (10,5,33,@seed_time - INTERVAL 4 MINUTE),
  (11,2,36,@seed_time - INTERVAL 401 MINUTE),
  (11,10,36,@seed_time - INTERVAL 401 MINUTE),
  (12,2,39,@seed_time - INTERVAL 500 MINUTE),
  (12,12,39,@seed_time - INTERVAL 500 MINUTE),
  (13,6,41,@seed_time - INTERVAL 375 MINUTE),
  (13,15,41,@seed_time - INTERVAL 375 MINUTE),
  (14,2,43,@seed_time - INTERVAL 42 MINUTE),
  (14,25,44,@seed_time - INTERVAL 35 MINUTE),
  (15,2,49,@seed_time - INTERVAL 1575 MINUTE),
  (15,44,49,@seed_time - INTERVAL 1575 MINUTE);

INSERT INTO user_blocks(blocker_id,blocked_id) VALUES(29,30),(2,44);

INSERT INTO moderation_decisions(id,target_type,target_id,handler_id,action,decision_note,target_user_id)
VALUES(1,'POST',1,1,'DISMISSED','配图已标明为个人走访草图，楼内回复补充了取号机位置。',2);
INSERT INTO reports(reporter_id,target_type,target_id,target_owner_id,reason,description,evidence_snapshot,
                    evidence_file_ids,status,moderation_decision_id,handled_at)
SELECT 5,'POST',p.id,p.author_id,'配图位置待核实','草图上的西门和走廊方向看着与我熟悉的入口不同，请核对是否会让第一次来的人走错。',
       JSON_OBJECT('title',p.title,'content',p.content,'tags',
                   (SELECT JSON_ARRAYAGG(tag) FROM post_tags WHERE post_id=p.id),'status',IF(p.comments_closed, 'CLOSED', p.status)),
       JSON_ARRAY(29),'DISMISSED',1,NOW()
FROM posts p WHERE p.id=1;
INSERT INTO reports(reporter_id,target_type,target_id,target_owner_id,reason,description,evidence_snapshot,
                    evidence_file_ids,status,moderation_decision_id,handled_at)
SELECT 2,'MESSAGE',m.id,m.sender_id,'反复推销','我明确拒绝了团购邀请，对方还在发广告。',
       JSON_OBJECT('messages',(SELECT JSON_ARRAYAGG(JSON_OBJECT('id',id,'senderId',sender_id,'content',content))
                               FROM messages WHERE conversation_id=m.conversation_id)),
       JSON_ARRAY(),'PENDING',NULL,NULL
FROM messages m JOIN conversations c ON c.last_message_id=m.id WHERE c.id=15;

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
SELECT u.id,DATE(@seed_time - INTERVAL d.days_ago DAY),5,DATE(@seed_time - INTERVAL d.days_ago DAY) + INTERVAL 8 HOUR
FROM users u CROSS JOIN (SELECT 1 AS days_ago UNION ALL SELECT 2 UNION ALL SELECT 4 UNION ALL SELECT 6) d
WHERE u.id IN (2,3,5,9,12,17) AND MOD(u.id+d.days_ago,3)<>0;
INSERT INTO seed_ledger(user_id,type,delta,frozen,occurred_at,biz_type,remark)
SELECT user_id,'DAILY_CHECK_IN',reward_amount,0,created_at,'CHECK_IN','每日签到' FROM point_check_ins;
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
INSERT INTO notifications(receiver_id,type,title,content,related_type,related_id,actor_id,reply_id,read_at,created_at)
SELECT 3,'REPLY_PINNED','回复已被置顶',title,'POST',id,author_id,pinned_reply_id,
       @seed_time - INTERVAL 174 HOUR,@seed_time - INTERVAL 175 HOUR FROM posts WHERE id=1;
INSERT INTO notifications(receiver_id,type,title,content,related_type,related_id,actor_id,reply_id,created_at)
SELECT r.author_id,'REPLY_PINNED','回复已被置顶',p.title,'POST',p.id,p.author_id,r.id,r.created_at + INTERVAL 2 MINUTE
FROM posts p JOIN replies r ON r.id=p.pinned_reply_id WHERE p.id IN (51,52);
INSERT INTO notifications(receiver_id,type,title,content,related_type,related_id,actor_id,read_at,created_at)
SELECT provider_id,'COMPLETION_CONFIRMED','任务已完成',f.title,'TASK',f.id,f.requester_id,
       @seed_time - INTERVAL 147 HOUR,f.completed_at FROM tasks f WHERE f.id=1
UNION ALL
SELECT 3,'REVIEW_RECEIVED','收到合作评价','对方给出了 5 星评价','TASK',1,2,
       @seed_time - INTERVAL 143 HOUR,@seed_time - INTERVAL 145 HOUR
UNION ALL
SELECT t.requester_id,'APPLICATION_CREATED','收到新的任务申请',t.title,'TASK',a.task_id,a.applicant_id,
       IF(a.id=3,@seed_time - INTERVAL 7 HOUR,NULL),a.created_at
FROM task_applications a JOIN tasks t ON t.id=a.task_id WHERE a.status='PENDING'
UNION ALL
SELECT f.requester_id,'DIRECT_ACCEPTED','任务已确定接单者',f.title,'TASK',f.id,f.provider_id,NULL,f.accepted_at
FROM tasks f WHERE f.id=9 OR f.id>=77 AND f.provider_id IS NOT NULL
UNION ALL
SELECT f.requester_id,'PROOF_SUBMITTED','对方已提交完成说明，请验收',f.title,'TASK',f.id,f.provider_id,NULL,p.submitted_at
FROM tasks f JOIN completion_proofs p ON p.task_id=f.id WHERE f.id=10;
INSERT INTO notifications(receiver_id,type,title,content,related_type,related_id,actor_id,created_at,read_at)
SELECT followee_id,'USER_FOLLOWED','新增关注','有同学关注了你。','USER',follower_id,follower_id,created_at,IF(created_at<@seed_time - INTERVAL 1 DAY,created_at+INTERVAL 1 HOUR,NULL)
FROM user_follows;
UPDATE notifications SET proof_id=1 WHERE type='COMPLETION_CONFIRMED';
UPDATE notifications SET proof_id=3 WHERE type='PROOF_SUBMITTED';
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

COMMIT;
