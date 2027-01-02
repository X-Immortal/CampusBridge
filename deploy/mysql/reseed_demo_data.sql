SET NAMES utf8mb4;
START TRANSACTION;
SET @seed_time=NOW();

-- 批量插入时使用 48 位毫秒时间戳，随机部分保留 UUIDv7 的版本位和变体位。
SET @seed_ms=UNIX_TIMESTAMP(@seed_time)*1000;
SET @uuid_time=UNHEX(LPAD(HEX(@seed_ms),12,'0'));
SET @random_mask=X'0fff3fffffffffffffff';
SET @version_variant=X'70008000000000000000';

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
  (X'01a2d609edca720f87b0a7b59f575e94', 'admin@campusbridge.test', @password_hash, 'ADMIN'),
  (X'01a2d609edcb772e9ce66bd8403ac105', 'chenyue@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609edcc71aeb9ad416de5ad5f67', 'liangfan@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609edcd72a3bdfa8bde4bbb63fa', 'sunqi@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609edce714ba7ed95b0ef8a8f91', 'zhouting@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609edcf755993a4f174eb820003', 'wanghao@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609edd07742bfba8857867d0ebc', 'lujia@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609edd27035bd0f9cedfe8713da', 'helin@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609edd37214b8d062bfb14b5198', 'gaoyuan@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609edd47098aad9111a56a9dbcf', 'pengxin@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609edd577429fc65b0d484354fd', 'tangyi@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609edd673e8a202672e6bb973e3', 'xuyun@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609edd775b38f1747b47a948533', 'shaoan@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609edd876888ebb8fe101ee7786', 'qiaonan@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609edd9772b90eadd8dfd74d9fb', 'duzhe@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609edda7784905a5fc48f0a0f1f', 'fuying@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609eddc728083fdc9a8a55948b4', 'renke@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609eddd7055b5ecd0a6e057dffb', 'maomao@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609edde715a9a8ade6de8934529', 'yexin@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609eddf7751813326b68f2ea113', 'linmo@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609ede07077b1faed0636794008', 'songran@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609ede172f2b802a75a384c9b3d', 'jiangnan@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609ede2775fb28c6330238e32be', 'taole@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609ede372e6ac944653ff12f19e', 'guwen@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609ede4737e980baaafac09c916', 'luchen@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609ede57423bae1b63c8fef1fb5', 'xieyu@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609ede7775a809cbb9ad71a9956', 'yiran@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609ede87490993ae3633227b7a7', 'caixi@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609ede9701b9b59c44370d19158', 'qimu@campusbridge.test', @password_hash, 'USER'),
  (X'01a2d609edea75ea99bd3cbe86dec8e0', 'anran@campusbridge.test', @password_hash, 'USER');

INSERT INTO users(id,email,password_hash,role) VALUES
  (X'01a2d609edeb70b1b5e5a682e61e16bd','jiangzhixia@campusbridge.test',@password_hash,'USER'),
  (X'01a2d609edec74b9bb90068f7afd5af8','xuchang@campusbridge.test',@password_hash,'USER'),
  (X'01a2d609eded710888559b5ce85556d8','chengxiaoman@campusbridge.test',@password_hash,'USER'),
  (X'01a2d609edee72fe9b4d9564a7f6437b','linye@campusbridge.test',@password_hash,'USER'),
  (X'01a2d609edef74eebf5c21c15f13b228','linlin@campusbridge.test',@password_hash,'USER'),
  (X'01a2d609edf17634a70e0189c7d72b6c','chenxi@campusbridge.test',@password_hash,'USER'),
  (X'01a2d609edf275dfb36a93820924b262','chenran@campusbridge.test',@password_hash,'USER'),
  (X'01a2d609edf376199ccccd14d4d10cb6','gaohe@campusbridge.test',@password_hash,'USER'),
  (X'01a2d609edf473a1a418c156204c4aff','littlefish@campusbridge.test',@password_hash,'USER'),
  (X'01a2d609edf5740b8c1f54501073fcfd','xiaolu@campusbridge.test',@password_hash,'USER'),
  (X'01a2d609edf670b0a1d3d88cfbae1303','jiangwan@campusbridge.test',@password_hash,'USER'),
  (X'01a2d609edf771faa10fda5c8cf474ff','moon@campusbridge.test',@password_hash,'USER'),
  (X'01a2d609edf875259dce5b1329ccd116','wind@campusbridge.test',@password_hash,'USER'),
  (X'01a2d609edfa73ecb882137118107238','leaf@campusbridge.test',@password_hash,'USER');

UPDATE users SET created_at=@seed_time - INTERVAL (35 + MOD(CRC32(id)*7,23)) DAY;

INSERT INTO user_follows(follower_id,followee_id,created_at) VALUES
  (X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edcc71aeb9ad416de5ad5f67',@seed_time - INTERVAL 6 DAY),
  (X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609edcb772e9ce66bd8403ac105',@seed_time - INTERVAL 5 DAY),
  (X'01a2d609edcd72a3bdfa8bde4bbb63fa',X'01a2d609edcb772e9ce66bd8403ac105',@seed_time - INTERVAL 4 DAY),
  (X'01a2d609edce714ba7ed95b0ef8a8f91',X'01a2d609edcb772e9ce66bd8403ac105',@seed_time - INTERVAL 8 HOUR),
  (X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edce714ba7ed95b0ef8a8f91',@seed_time - INTERVAL 6 HOUR),
  (X'01a2d609ede7775a809cbb9ad71a9956',X'01a2d609edcc71aeb9ad416de5ad5f67',@seed_time - INTERVAL 2 HOUR),
  (X'01a2d609edd37214b8d062bfb14b5198',X'01a2d609edcb772e9ce66bd8403ac105',@seed_time - INTERVAL 12 DAY),
  (X'01a2d609edd37214b8d062bfb14b5198',X'01a2d609edcc71aeb9ad416de5ad5f67',@seed_time - INTERVAL 9 DAY),
  (X'01a2d609edd37214b8d062bfb14b5198',X'01a2d609edce714ba7ed95b0ef8a8f91',@seed_time - INTERVAL 7 DAY),
  (X'01a2d609edd37214b8d062bfb14b5198',X'01a2d609edd47098aad9111a56a9dbcf',@seed_time - INTERVAL 5 DAY),
  (X'01a2d609edd37214b8d062bfb14b5198',X'01a2d609edd673e8a202672e6bb973e3',@seed_time - INTERVAL 3 DAY),
  (X'01a2d609edd37214b8d062bfb14b5198',X'01a2d609eddc728083fdc9a8a55948b4',@seed_time - INTERVAL 26 HOUR),
  (X'01a2d609edd37214b8d062bfb14b5198',X'01a2d609edde715a9a8ade6de8934529',@seed_time - INTERVAL 20 HOUR),
  (X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edd37214b8d062bfb14b5198',@seed_time - INTERVAL 12 DAY),
  (X'01a2d609edce714ba7ed95b0ef8a8f91',X'01a2d609edd37214b8d062bfb14b5198',@seed_time - INTERVAL 7 DAY),
  (X'01a2d609eddc728083fdc9a8a55948b4',X'01a2d609edd37214b8d062bfb14b5198',@seed_time - INTERVAL 26 HOUR);

INSERT INTO user_follows(follower_id,followee_id,created_at) VALUES
  (X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edd47098aad9111a56a9dbcf',@seed_time - INTERVAL 36 HOUR),
  (X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edd673e8a202672e6bb973e3',@seed_time - INTERVAL 83 HOUR),
  (X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edde715a9a8ade6de8934529',@seed_time - INTERVAL 130 HOUR),
  (X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edeb70b1b5e5a682e61e16bd',@seed_time - INTERVAL 177 HOUR),
  (X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609edd775b38f1747b47a948533',@seed_time - INTERVAL 224 HOUR),
  (X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609eddc728083fdc9a8a55948b4',@seed_time - INTERVAL 271 HOUR),
  (X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609ede172f2b802a75a384c9b3d',@seed_time - INTERVAL 318 HOUR),
  (X'01a2d609edcd72a3bdfa8bde4bbb63fa',X'01a2d609edce714ba7ed95b0ef8a8f91',@seed_time - INTERVAL 365 HOUR),
  (X'01a2d609edcd72a3bdfa8bde4bbb63fa',X'01a2d609edd876888ebb8fe101ee7786',@seed_time - INTERVAL 412 HOUR),
  (X'01a2d609edce714ba7ed95b0ef8a8f91',X'01a2d609edde715a9a8ade6de8934529',@seed_time - INTERVAL 459 HOUR),
  (X'01a2d609edce714ba7ed95b0ef8a8f91',X'01a2d609ede4737e980baaafac09c916',@seed_time - INTERVAL 506 HOUR),
  (X'01a2d609edce714ba7ed95b0ef8a8f91',X'01a2d609edeb70b1b5e5a682e61e16bd',@seed_time - INTERVAL 74 HOUR),
  (X'01a2d609edcf755993a4f174eb820003',X'01a2d609edd37214b8d062bfb14b5198',@seed_time - INTERVAL 121 HOUR),
  (X'01a2d609edcf755993a4f174eb820003',X'01a2d609ede57423bae1b63c8fef1fb5',@seed_time - INTERVAL 168 HOUR),
  (X'01a2d609edd07742bfba8857867d0ebc',X'01a2d609edd27035bd0f9cedfe8713da',@seed_time - INTERVAL 215 HOUR),
  (X'01a2d609edd27035bd0f9cedfe8713da',X'01a2d609edeb70b1b5e5a682e61e16bd',@seed_time - INTERVAL 262 HOUR),
  (X'01a2d609edd47098aad9111a56a9dbcf',X'01a2d609edcb772e9ce66bd8403ac105',@seed_time - INTERVAL 309 HOUR),
  (X'01a2d609edd47098aad9111a56a9dbcf',X'01a2d609edd673e8a202672e6bb973e3',@seed_time - INTERVAL 356 HOUR),
  (X'01a2d609edd673e8a202672e6bb973e3',X'01a2d609edd47098aad9111a56a9dbcf',@seed_time - INTERVAL 403 HOUR),
  (X'01a2d609edd775b38f1747b47a948533',X'01a2d609edcc71aeb9ad416de5ad5f67',@seed_time - INTERVAL 450 HOUR),
  (X'01a2d609edd775b38f1747b47a948533',X'01a2d609edee72fe9b4d9564a7f6437b',@seed_time - INTERVAL 497 HOUR),
  (X'01a2d609edd876888ebb8fe101ee7786',X'01a2d609eddd7055b5ecd0a6e057dffb',@seed_time - INTERVAL 65 HOUR),
  (X'01a2d609edd9772b90eadd8dfd74d9fb',X'01a2d609edcf755993a4f174eb820003',@seed_time - INTERVAL 112 HOUR),
  (X'01a2d609eddc728083fdc9a8a55948b4',X'01a2d609edcc71aeb9ad416de5ad5f67',@seed_time - INTERVAL 159 HOUR),
  (X'01a2d609eddc728083fdc9a8a55948b4',X'01a2d609edeb70b1b5e5a682e61e16bd',@seed_time - INTERVAL 206 HOUR),
  (X'01a2d609eddd7055b5ecd0a6e057dffb',X'01a2d609edd876888ebb8fe101ee7786',@seed_time - INTERVAL 253 HOUR),
  (X'01a2d609edde715a9a8ade6de8934529',X'01a2d609edce714ba7ed95b0ef8a8f91',@seed_time - INTERVAL 300 HOUR),
  (X'01a2d609edde715a9a8ade6de8934529',X'01a2d609ede4737e980baaafac09c916',@seed_time - INTERVAL 347 HOUR),
  (X'01a2d609eddf7751813326b68f2ea113',X'01a2d609edd47098aad9111a56a9dbcf',@seed_time - INTERVAL 394 HOUR),
  (X'01a2d609eddf7751813326b68f2ea113',X'01a2d609edeb70b1b5e5a682e61e16bd',@seed_time - INTERVAL 441 HOUR),
  (X'01a2d609ede07077b1faed0636794008',X'01a2d609edce714ba7ed95b0ef8a8f91',@seed_time - INTERVAL 488 HOUR),
  (X'01a2d609ede07077b1faed0636794008',X'01a2d609edd775b38f1747b47a948533',@seed_time - INTERVAL 56 HOUR),
  (X'01a2d609ede172f2b802a75a384c9b3d',X'01a2d609edcc71aeb9ad416de5ad5f67',@seed_time - INTERVAL 103 HOUR),
  (X'01a2d609ede172f2b802a75a384c9b3d',X'01a2d609edd775b38f1747b47a948533',@seed_time - INTERVAL 150 HOUR),
  (X'01a2d609ede2775fb28c6330238e32be',X'01a2d609edcb772e9ce66bd8403ac105',@seed_time - INTERVAL 197 HOUR),
  (X'01a2d609ede372e6ac944653ff12f19e',X'01a2d609eded710888559b5ce85556d8',@seed_time - INTERVAL 244 HOUR),
  (X'01a2d609ede4737e980baaafac09c916',X'01a2d609edce714ba7ed95b0ef8a8f91',@seed_time - INTERVAL 291 HOUR),
  (X'01a2d609ede57423bae1b63c8fef1fb5',X'01a2d609edd37214b8d062bfb14b5198',@seed_time - INTERVAL 338 HOUR),
  (X'01a2d609edeb70b1b5e5a682e61e16bd',X'01a2d609edce714ba7ed95b0ef8a8f91',@seed_time - INTERVAL 385 HOUR),
  (X'01a2d609edeb70b1b5e5a682e61e16bd',X'01a2d609eded710888559b5ce85556d8',@seed_time - INTERVAL 432 HOUR),
  (X'01a2d609edeb70b1b5e5a682e61e16bd',X'01a2d609edf376199ccccd14d4d10cb6',@seed_time - INTERVAL 479 HOUR),
  (X'01a2d609edec74b9bb90068f7afd5af8',X'01a2d609edee72fe9b4d9564a7f6437b',@seed_time - INTERVAL 47 HOUR),
  (X'01a2d609edec74b9bb90068f7afd5af8',X'01a2d609ede57423bae1b63c8fef1fb5',@seed_time - INTERVAL 94 HOUR),
  (X'01a2d609eded710888559b5ce85556d8',X'01a2d609edeb70b1b5e5a682e61e16bd',@seed_time - INTERVAL 141 HOUR),
  (X'01a2d609edee72fe9b4d9564a7f6437b',X'01a2d609edec74b9bb90068f7afd5af8',@seed_time - INTERVAL 188 HOUR),
  (X'01a2d609edef74eebf5c21c15f13b228',X'01a2d609edcb772e9ce66bd8403ac105',@seed_time - INTERVAL 235 HOUR),
  (X'01a2d609edf17634a70e0189c7d72b6c',X'01a2d609ede07077b1faed0636794008',@seed_time - INTERVAL 282 HOUR),
  (X'01a2d609edf275dfb36a93820924b262',X'01a2d609edeb70b1b5e5a682e61e16bd',@seed_time - INTERVAL 329 HOUR),
  (X'01a2d609edf376199ccccd14d4d10cb6',X'01a2d609edeb70b1b5e5a682e61e16bd',@seed_time - INTERVAL 376 HOUR),
  (X'01a2d609edf473a1a418c156204c4aff',X'01a2d609edde715a9a8ade6de8934529',@seed_time - INTERVAL 423 HOUR),
  (X'01a2d609edf5740b8c1f54501073fcfd',X'01a2d609edd37214b8d062bfb14b5198',@seed_time - INTERVAL 470 HOUR),
  (X'01a2d609edf670b0a1d3d88cfbae1303',X'01a2d609edd27035bd0f9cedfe8713da',@seed_time - INTERVAL 38 HOUR),
  (X'01a2d609edf771faa10fda5c8cf474ff',X'01a2d609eded710888559b5ce85556d8',@seed_time - INTERVAL 85 HOUR),
  (X'01a2d609edf875259dce5b1329ccd116',X'01a2d609edcf755993a4f174eb820003',@seed_time - INTERVAL 132 HOUR),
  (X'01a2d609edfa73ecb882137118107238',X'01a2d609edd876888ebb8fe101ee7786',@seed_time - INTERVAL 179 HOUR);

INSERT INTO user_profiles(id,user_id,nickname,campus,college,bio,interest_tags,skill_tags) VALUES
  (X'01a2d609ee8a709c979613145fc9841a',X'01a2d609edca720f87b0a7b59f575e94', '平台管理员', '仙林', '软件学院', '校园认证和举报处理', JSON_ARRAY('治理', '审核'), JSON_ARRAY('协调', '值班')),
  (X'01a2d609ee8b75029ad6e67e7b7ee794',X'01a2d609edcb772e9ce66bd8403ac105', '陈月', '仙林', '软件学院', '杜厦三楼常驻 / 软工在读', JSON_ARRAY('跑腿', '摄影'), JSON_ARRAY('前端', '文档')),
  (X'01a2d609ee8c76f1908808d348c39f91',X'01a2d609edcc71aeb9ad416de5ad5f67', '梁帆', '仙林', '计算机学院', '修电脑看缘分，修完一般会多两颗螺丝', JSON_ARRAY('技术', '二手'), JSON_ARRAY('Linux', '算法')),
  (X'01a2d609ee8d77489b98dbd62818e2c0',X'01a2d609edcd72a3bdfa8bde4bbb63fa', '77不早八', '鼓楼', '商学院', '鼓楼 / 校车末班车常客', JSON_ARRAY('代办', '表格'), JSON_ARRAY('Excel', '沟通')),
  (X'01a2d609ee8e71d28dacb55bfdfeffcf',X'01a2d609edce714ba7ed95b0ef8a8f91', '周婷', '仙林', '新闻传播学院', '校报摄影。要原图说下场次和衣服颜色就好', JSON_ARRAY('活动', '写作'), JSON_ARRAY('摄影', '宣传')),
  (X'01a2d609ee8f72d3aa6f0314f0d788c2',X'01a2d609edcf755993a4f174eb820003', '空心三不沾', '仙林', '物理学院', '', JSON_ARRAY('快递', '实验'), JSON_ARRAY('搬运', '整理')),
  (X'01a2d609ee9172de82def15e4dea6770',X'01a2d609edd07742bfba8857867d0ebc', '睡到交班', '鼓楼', '医学院', '见习中 回得慢', JSON_ARRAY('医疗', '跑腿'), JSON_ARRAY('耐心', '执行')),
  (X'01a2d609ee9277bebca3ef39ece293f3',X'01a2d609edd27035bd0f9cedfe8713da', 'Hélo', '仙林', '外国语学院', '想去看悲惨世界😭', JSON_ARRAY('英语', '法语'), JSON_ARRAY('口语', '翻译')),
  (X'01a2d609ee93776c8c1c80b9c956febd',X'01a2d609edd37214b8d062bfb14b5198', '高远', '仙林', '地理与海洋科学学院', '仙林骑车通勤 车筐可带货', JSON_ARRAY('骑行', '地图'), JSON_ARRAY('跑腿', '导航')),
  (X'01a2d609ee94717196476ab16b76135a',X'01a2d609edd47098aad9111a56a9dbcf', 'penny', '仙林', '文学院', '二手书长期收。人文社老版优先', JSON_ARRAY('二手书', '课程'), JSON_ARRAY('整理', '答疑')),
  (X'01a2d609ee95705db957569e5bfbb976',X'01a2d609edd577429fc65b0d484354fd', '小唐', '鼓楼', '法学院', '', JSON_ARRAY('办事', '咨询'), JSON_ARRAY('法条检索', '沟通')),
  (X'01a2d609ee96762e881a1c0095422ec4',X'01a2d609edd673e8a202672e6bb973e3', '云吞不加葱', '仙林', '环境学院', '摆摊、种花、捡纸箱', JSON_ARRAY('社团', '公益'), JSON_ARRAY('组织', '提醒')),
  (X'01a2d609ee977387bf764678ee62eaac',X'01a2d609edd775b38f1747b47a948533', '烙铁借我一下', '仙林', '工程管理学院', '工具借出去三个月了还没回来', JSON_ARRAY('工具', '维修'), JSON_ARRAY('焊接', '安装')),
  (X'01a2d609ee9876aabd1c765b9a9fa44d',X'01a2d609edd876888ebb8fe101ee7786', '乔楠', '鼓楼', '历史学院', '在收南园老照片', JSON_ARRAY('讲座', '二手'), JSON_ARRAY('沟通', '记录')),
  (X'01a2d609ee9a712a8a5fe09e29f993c9',X'01a2d609edd9772b90eadd8dfd74d9fb', 'ker', '仙林', '数学学院', '数学系，网球课挣扎中', JSON_ARRAY('数学', '答疑'), JSON_ARRAY('高数', '线代')),
  (X'01a2d609ee9b742087204569c02d8da6',X'01a2d609edda7784905a5fc48f0a0f1f', 'fufu', '仙林', '化学化工学院', '周四全天实验', JSON_ARRAY('实验', '代拿'), JSON_ARRAY('细致', '协作')),
  (X'01a2d609ee9c76a48a013e9109fbe244',X'01a2d609eddc728083fdc9a8a55948b4', 'rk', '仙林', '人工智能学院', '研一｜视觉｜吉他水平止步于F和弦', JSON_ARRAY('脚本', 'Linux'), JSON_ARRAY('Python', '部署')),
  (X'01a2d609ee9d74718997cdaa6bb82da9',X'01a2d609eddd7055b5ecd0a6e057dffb', '漏勺', '鼓楼', '社会学院', '最近每天都在听自己录音，救命', JSON_ARRAY('问卷', '访谈'), JSON_ARRAY('采访', '整理')),
  (X'01a2d609ee9e76feb174ae12697f48fd',X'01a2d609edde715a9a8ade6de8934529', '叶欣', '仙林', '生命科学学院', '早起看鸟，晚上整理照片。刚学会分辨白头鹎和乌头翁。', JSON_ARRAY('早起', '实验'), JSON_ARRAY('守时', '细心')),
  (X'01a2d609ee9f701299db4011f42f0a46',X'01a2d609eddf7751813326b68f2ea113', '林墨', '仙林', '哲学系', '', JSON_ARRAY('讲座', '阅读'), JSON_ARRAY('记录', '交流')),
  (X'01a2d609eea0778592e3a2857e8da0d3',X'01a2d609ede07077b1faed0636794008', '赶图中…', '鼓楼', '建筑与城市规划学院', '求一张不粘胶的切割垫', JSON_ARRAY('打印', '模型'), JSON_ARRAY('排版', '采购')),
  (X'01a2d609eea17570aa6a3293dc48951b',X'01a2d609ede172f2b802a75a384c9b3d', '楠', '仙林', '电子科学与工程学院', '键盘，有线耳机，电子垃圾', JSON_ARRAY('硬件', '元件'), JSON_ARRAY('焊接', '调试')),
  (X'01a2d609eea27173b4df8a61673befd4',X'01a2d609ede2775fb28c6330238e32be', '再学五分钟', '仙林', '教育研究院', '', JSON_ARRAY('自习', '复习'), JSON_ARRAY('组织', '提醒')),
  (X'01a2d609eea3752c952df5d02d8d3997',X'01a2d609ede372e6ac944653ff12f19e', '雯🌷', '鼓楼', '国际关系学院', '交换中，有事站内留言', JSON_ARRAY('国际生', '咨询'), JSON_ARRAY('英文邮件', '沟通')),
  (X'01a2d609eea5743bac3ee9a6c8f1e810',X'01a2d609ede4737e980baaafac09c916', '陆宸', '仙林', '天文与空间科学学院', '天文社。看云比看星星多', JSON_ARRAY('夜跑', '急单'), JSON_ARRAY('守时', '搬运')),
  (X'01a2d609eea67365887741118adcef1a',X'01a2d609ede57423bae1b63c8fef1fb5', '谢雨', '仙林', '管理学院', '5k pb 24:38', JSON_ARRAY('资料', '代办'), JSON_ARRAY('表格', '归档')),
  (X'01a2d609eea771da8b0cb45077a8227d',X'01a2d609ede7775a809cbb9ad71a9956', '依然', '仙林', '软件学院', '大一 / 在认路了', JSON_ARRAY('新生', '问路'), JSON_ARRAY('沟通', '记录')),
  (X'01a2d609eea871c986935b5428c940cd',X'01a2d609ede87490993ae3633227b7a7', 'cy', '鼓楼', '商学院', '鼓楼蹲一个饭搭子', JSON_ARRAY('表格', '学习'), JSON_ARRAY('整理', '执行')),
  (X'01a2d609eea973c0a6cdad7f91ccdc64',X'01a2d609ede9701b9b59c44370d19158', '齐木', '仙林', '信息管理学院', '', JSON_ARRAY('二手', '咨询'), JSON_ARRAY('检索', '写作')),
  (X'01a2d609eeaa72398c73d488a8c93d13',X'01a2d609edea75ea99bd3cbe86dec8e0', '安安', '鼓楼', '文学院', '收散文集', JSON_ARRAY('讲座', '书单'), JSON_ARRAY('校对', '记录'));

INSERT INTO user_profiles(id,user_id,nickname,campus,college,bio,interest_tags,skill_tags) VALUES
  (X'01a2d609eeab739c82934b16097741c2',X'01a2d609edeb70b1b5e5a682e61e16bd','江知夏','浦口','艺术学院','把排练室的旧唱片挨个听一遍。',JSON_ARRAY('黑胶','乐队'),JSON_ARRAY('贝斯','录音')),
  (X'01a2d609eeac76d3b4e1b6208338deec',X'01a2d609edec74b9bb90068f7afd5af8','徐畅','苏州','智能科学与技术学院','喜欢跑步，刚刚熬过第一个十公里。',JSON_ARRAY('夜跑','桌游'),JSON_ARRAY('Python','配速')),
  (X'01a2d609eeae7353ab6ffd855a80c209',X'01a2d609eded710888559b5ce85556d8','程小满','浦口','传媒学院','爱做饭也爱拍照，最近在攒一本宿舍食谱。',JSON_ARRAY('美食','摄影'),JSON_ARRAY('烘焙','修图')),
  (X'01a2d609eeaf7094b98154b040e777f8',X'01a2d609edee72fe9b4d9564a7f6437b','LY','苏州','集成电路学院','苏州，篮球群缺人可以喊我',JSON_ARRAY('球类','手工'),JSON_ARRAY('焊接','木工')),
  (X'01a2d609eeb0770bab8ca7b29275ba65',X'01a2d609edef74eebf5c21c15f13b228','林林不迟到','仙林','文学院','猫毛过敏的云养猫选手。',JSON_ARRAY('猫','推理'),JSON_ARRAY()),
  (X'01a2d609eeb1712b9990a5e87c6c1ab7',X'01a2d609edf17634a70e0189c7d72b6c','陈小希','鼓楼','建筑学院','常年缺切割垫。',JSON_ARRAY('模型'),JSON_ARRAY('素描')),
  (X'01a2d609eeb276918581f42086066dc5',X'01a2d609edf275dfb36a93820924b262','陈然','苏州','数学学院','',JSON_ARRAY('音乐'),JSON_ARRAY()),
  (X'01a2d609eeb370b4b9fce2facae2e9ca',X'01a2d609edf376199ccccd14d4d10cb6','禾禾','浦口','艺术学院','练琴打卡中',JSON_ARRAY('钢琴'),JSON_ARRAY('视唱')),
  (X'01a2d609eeb5761f909991129542c762',X'01a2d609edf473a1a418c156204c4aff','小鱼干','仙林','生命科学学院','今天在湖边看到了翠鸟！',JSON_ARRAY('观鸟','徒步'),JSON_ARRAY('剪辑')),
  (X'01a2d609eeb67014b4f8c0ae6ae757df',X'01a2d609edf5740b8c1f54501073fcfd','陆小路','鼓楼','医学院','',JSON_ARRAY('骑行'),JSON_ARRAY()),
  (X'01a2d609eeb775aab858f62f045e301f',X'01a2d609edf670b0a1d3d88cfbae1303','晚','仙林','外国语学院','法语听力全靠猜',JSON_ARRAY('电影','法语'),JSON_ARRAY('翻译')),
  (X'01a2d609eeb875fcbfb4242b937b19e4',X'01a2d609edf771faa10fda5c8cf474ff','月亮打烊了','苏州','软件学院','咖啡因减量中。',JSON_ARRAY('咖啡'),JSON_ARRAY('手冲')),
  (X'01a2d609eeb97339829916e6fee9c4b0',X'01a2d609edf875259dce5b1329ccd116','风穿过看台','仙林','教育学院','',JSON_ARRAY('足球'),JSON_ARRAY()),
  (X'01a2d609eeba7358811142217f772f70',X'01a2d609edfa73ecb882137118107238','叶子','浦口','传媒学院','社刊美编，最近收过刊',JSON_ARRAY('拼贴'),JSON_ARRAY('排版'));

INSERT INTO files(id,uploader_id,purpose,relative_path,file_name,content_type,size) VALUES
  (X'01a2d609edfb7631b93607b8d2842370',X'01a2d609edca720f87b0a7b59f575e94','VERIFICATION','demo/sample-1.png','sample-1.png','image/png',2340),
  (X'01a2d609edfc70bd99a04f4075e89afc',X'01a2d609edcb772e9ce66bd8403ac105','VERIFICATION','demo/sample-2.png','sample-2.png','image/png',2349),
  (X'01a2d609edfd70acb825547041295e18',X'01a2d609edcc71aeb9ad416de5ad5f67','VERIFICATION','demo/sample-3.png','sample-3.png','image/png',2348),
  (X'01a2d609edfe70bfa47db33ec4254e92',X'01a2d609edcd72a3bdfa8bde4bbb63fa','VERIFICATION','demo/sample-4.png','sample-4.png','image/png',2340),
  (X'01a2d609edff74ce8c02094a2767fdc8',X'01a2d609edce714ba7ed95b0ef8a8f91','VERIFICATION','demo/sample-5.png','sample-5.png','image/png',2336),
  (X'01a2d609ee0072b59d1379c26c95c415',X'01a2d609edcf755993a4f174eb820003','VERIFICATION','demo/sample-6.png','sample-6.png','image/png',2348),
  (X'01a2d609ee0176f6bd9d81a346d27407',X'01a2d609edd07742bfba8857867d0ebc','VERIFICATION','demo/sample-7.png','sample-7.png','image/png',2339),
  (X'01a2d609ee02715f8f65f57dbd58af2e',X'01a2d609edd27035bd0f9cedfe8713da','VERIFICATION','demo/sample-8.png','sample-8.png','image/png',2349),
  (X'01a2d609ee047345b438ae13698d9acc',X'01a2d609edd37214b8d062bfb14b5198','VERIFICATION','demo/sample-9.png','sample-9.png','image/png',2357),
  (X'01a2d609ee05767ab7d45836fdb5e987',X'01a2d609edd47098aad9111a56a9dbcf','VERIFICATION','demo/sample-10.png','sample-10.png','image/png',2357),
  (X'01a2d609ee067138b4fd6a20fd984293',X'01a2d609edd577429fc65b0d484354fd','VERIFICATION','demo/sample-11.png','sample-11.png','image/png',2351),
  (X'01a2d609ee0771908e2711cc8127b644',X'01a2d609edd673e8a202672e6bb973e3','VERIFICATION','demo/sample-12.png','sample-12.png','image/png',2367),
  (X'01a2d609ee0871ec87b7bcfa713cd447',X'01a2d609edd775b38f1747b47a948533','VERIFICATION','demo/sample-13.png','sample-13.png','image/png',2363),
  (X'01a2d609ee0973b2a34ac75af2b3cb72',X'01a2d609edd876888ebb8fe101ee7786','VERIFICATION','demo/sample-14.png','sample-14.png','image/png',2359),
  (X'01a2d609ee0a7773accfd36510b5d961',X'01a2d609edd9772b90eadd8dfd74d9fb','VERIFICATION','demo/sample-15.png','sample-15.png','image/png',2359),
  (X'01a2d609ee0b7271ba5effa46a44d3a2',X'01a2d609edda7784905a5fc48f0a0f1f','VERIFICATION','demo/sample-16.png','sample-16.png','image/png',2365),
  (X'01a2d609ee0c75b68eadcfa9a6cb16d1',X'01a2d609eddc728083fdc9a8a55948b4','VERIFICATION','demo/sample-17.png','sample-17.png','image/png',2362),
  (X'01a2d609ee0d75478e428fba02c482a2',X'01a2d609eddd7055b5ecd0a6e057dffb','VERIFICATION','demo/sample-18.png','sample-18.png','image/png',2364),
  (X'01a2d609ee0f70409b78d1d8e95ea184',X'01a2d609edde715a9a8ade6de8934529','VERIFICATION','demo/sample-19.png','sample-19.png','image/png',2368),
  (X'01a2d609ee107003be4057cd1588940e',X'01a2d609eddf7751813326b68f2ea113','VERIFICATION','demo/sample-20.png','sample-20.png','image/png',2363),
  (X'01a2d609ee117237a67b0569b3a0add5',X'01a2d609ede07077b1faed0636794008','VERIFICATION','demo/sample-21.png','sample-21.png','image/png',2360),
  (X'01a2d609ee1273fe8e3c34ccd17201c3',X'01a2d609ede172f2b802a75a384c9b3d','VERIFICATION','demo/sample-22.png','sample-22.png','image/png',2361),
  (X'01a2d609ee1376c882ec840e64bf0f47',X'01a2d609ede2775fb28c6330238e32be','VERIFICATION','demo/sample-23.png','sample-23.png','image/png',2366),
  (X'01a2d609ee1471b7bc859c0216e98436',X'01a2d609ede372e6ac944653ff12f19e','VERIFICATION','demo/sample-24.png','sample-24.png','image/png',2362),
  (X'01a2d609ee1571bc8bdf85b782038318',X'01a2d609ede4737e980baaafac09c916','VERIFICATION','demo/sample-25.png','sample-25.png','image/png',2366),
  (X'01a2d609ee167362acaed8e06f5cfdd4',X'01a2d609ede57423bae1b63c8fef1fb5','VERIFICATION','demo/sample-26.png','sample-26.png','image/png',2368),
  (X'01a2d609ee1877c0a289900851eae587',X'01a2d609ede7775a809cbb9ad71a9956','VERIFICATION','demo/sample-27.png','sample-27.png','image/png',2362),
  (X'01a2d609ee19744781be2d1fd58b4036',X'01a2d609ede87490993ae3633227b7a7','VERIFICATION','demo/sample-28.png','sample-28.png','image/png',2369),
  (X'01a2d609ee1a71afa86fbd50f8dd5667',X'01a2d609edcc71aeb9ad416de5ad5f67','COMPLETION_PROOF','demo/exhibit-handoff-list.png','exhibit-handoff-list.png','image/png',46548),
  (X'01a2d609ee1b707d8882673ff72f0fde',X'01a2d609edcc71aeb9ad416de5ad5f67','DISPUTE_EVIDENCE','demo/classroom-request-copy.png','classroom-request-copy.png','image/png',44575),
  (X'01a2d609ee1c708cb9fd2410b349434b',X'01a2d609edcc71aeb9ad416de5ad5f67','MESSAGE','demo/exhibit-delivery-slip.png','exhibit-delivery-slip.png','image/png',41639),
  (X'01a2d609ee1d7699a99f7271e9d850b5',X'01a2d609edcb772e9ce66bd8403ac105','POST','demo/library-outlets.png','library-outlets.png','image/png',29867);

INSERT INTO files(id,uploader_id,purpose,relative_path,file_name,content_type,size,created_at) VALUES
  (X'01a2d609ee1e740ca73358ad15a4317d',X'01a2d609edeb70b1b5e5a682e61e16bd','VERIFICATION','demo/sample-29.png','sample-29.png','image/png',2325,@seed_time - INTERVAL 720 HOUR),
  (X'01a2d609ee207082975ae613a06e03f6',X'01a2d609edec74b9bb90068f7afd5af8','VERIFICATION','demo/sample-30.png','sample-30.png','image/png',2307,@seed_time - INTERVAL 720 HOUR),
  (X'01a2d609ee21779abf46fba5480371a4',X'01a2d609eded710888559b5ce85556d8','VERIFICATION','demo/sample-31.png','sample-31.png','image/png',2317,@seed_time - INTERVAL 720 HOUR),
  (X'01a2d609ee22767daf8560ae66be6a9c',X'01a2d609edee72fe9b4d9564a7f6437b','VERIFICATION','demo/sample-32.png','sample-32.png','image/png',2421,@seed_time - INTERVAL 720 HOUR),
  (X'01a2d609ee2377faa3cfb77a8b49bab2',X'01a2d609edcb772e9ce66bd8403ac105','AVATAR','demo/pexels-156934.jpg','pexels-156934.jpg','image/jpeg',6876,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee247647b0b76ee4c381ad17',X'01a2d609edcc71aeb9ad416de5ad5f67','AVATAR','demo/pexels-2115257.jpg','pexels-2115257.jpg','image/jpeg',8731,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee2577598c8f154f694c7c06',X'01a2d609edcd72a3bdfa8bde4bbb63fa','AVATAR','demo/pexels-1831234.jpg','pexels-1831234.jpg','image/jpeg',1978,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee2673d1bce96b5222bf24e0',X'01a2d609edce714ba7ed95b0ef8a8f91','AVATAR','demo/pexels-274973.jpg','pexels-274973.jpg','image/jpeg',3874,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee27717da80348e8f99bee1d',X'01a2d609edcf755993a4f174eb820003','AVATAR','demo/pexels-2253275.jpg','pexels-2253275.jpg','image/jpeg',7692,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee2876639ee1a29c7c30b8d4',X'01a2d609edd07742bfba8857867d0ebc','AVATAR','demo/pexels-736230.jpg','pexels-736230.jpg','image/jpeg',10812,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee2a74febe0e37057346567e',X'01a2d609edd27035bd0f9cedfe8713da','AVATAR','demo/pexels-164936.jpg','pexels-164936.jpg','image/jpeg',17232,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee2b76759c2ee08971ca3312',X'01a2d609edd37214b8d062bfb14b5198','AVATAR','demo/pexels-207779.jpg','pexels-207779.jpg','image/jpeg',3460,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee2c7650a06f31806cdb8e79',X'01a2d609edd47098aad9111a56a9dbcf','AVATAR','demo/pexels-46274.jpg','pexels-46274.jpg','image/jpeg',6213,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee2d75398138beb0ba0a5fe3',X'01a2d609edd577429fc65b0d484354fd','AVATAR','demo/pexels-1366919.jpg','pexels-1366919.jpg','image/jpeg',16284,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee2e73f6af789c9ba0c09f1d',X'01a2d609edd673e8a202672e6bb973e3','AVATAR','demo/pexels-1407305.jpg','pexels-1407305.jpg','image/jpeg',18821,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee2f72f29af1b6b35b8ca640',X'01a2d609edd775b38f1747b47a948533','AVATAR','demo/pexels-1276553.jpg','pexels-1276553.jpg','image/jpeg',8246,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee30770cb46cb43692978ee4',X'01a2d609edd876888ebb8fe101ee7786','AVATAR','demo/pexels-374574.jpg','pexels-374574.jpg','image/jpeg',12327,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee3177efa5f29af55cd6ad52',X'01a2d609edd9772b90eadd8dfd74d9fb','AVATAR','demo/pexels-1005644.jpg','pexels-1005644.jpg','image/jpeg',17847,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee32715398adb2db418e6580',X'01a2d609eddc728083fdc9a8a55948b4','AVATAR','demo/pexels-617278.jpg','pexels-617278.jpg','image/jpeg',5811,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee3472d2bfb103efe3215255',X'01a2d609eddd7055b5ecd0a6e057dffb','AVATAR','demo/pexels-1269968.jpg','pexels-1269968.jpg','image/jpeg',12535,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee357621ab85335e3b2a3eae',X'01a2d609edde715a9a8ade6de8934529','AVATAR','demo/pexels-462118.jpg','pexels-462118.jpg','image/jpeg',8771,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee36721da09356460e4582d5',X'01a2d609eddf7751813326b68f2ea113','AVATAR','demo/pexels-1631677.jpg','pexels-1631677.jpg','image/jpeg',3586,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee3777b1a190f791c3532909',X'01a2d609ede07077b1faed0636794008','AVATAR','demo/pexels-963278.jpg','pexels-963278.jpg','image/jpeg',9552,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee3876b4b6b595011fbabe2c',X'01a2d609ede172f2b802a75a384c9b3d','AVATAR','demo/pexels-270288.jpg','pexels-270288.jpg','image/jpeg',3770,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee3973b297d905b022c81387',X'01a2d609ede2775fb28c6330238e32be','AVATAR','demo/pexels-225406.jpg','pexels-225406.jpg','image/jpeg',6383,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee3a74a5897f234902ad1ea3',X'01a2d609ede372e6ac944653ff12f19e','AVATAR','demo/pexels-1108099.jpg','pexels-1108099.jpg','image/jpeg',7467,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee3b7065b845a2b2b11ef270',X'01a2d609ede4737e980baaafac09c916','AVATAR','demo/pexels-110854.jpg','pexels-110854.jpg','image/jpeg',5861,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee3c71b18f853035dd25a696',X'01a2d609ede57423bae1b63c8fef1fb5','AVATAR','demo/pexels-931168.jpg','pexels-931168.jpg','image/jpeg',19882,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee3e778793af86ec9facbfc8',X'01a2d609ede7775a809cbb9ad71a9956','AVATAR','demo/pexels-1172064.jpg','pexels-1172064.jpg','image/jpeg',24320,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee3f70208b103d5782b5c4c2',X'01a2d609ede9701b9b59c44370d19158','AVATAR','demo/pexels-320014.jpg','pexels-320014.jpg','image/jpeg',9797,@seed_time - INTERVAL 673 HOUR),
  (X'01a2d609ee407580bdf3de0a4365c715',X'01a2d609edcb772e9ce66bd8403ac105','POST','demo/pexels-1543793.jpg','pexels-1543793.jpg','image/jpeg',35619,@seed_time - INTERVAL 20 MINUTE),
  (X'01a2d609ee4175e8ad4d0a7131288d95',X'01a2d609eded710888559b5ce85556d8','POST','demo/pexels-2347311.jpg','pexels-2347311.jpg','image/jpeg',133214,@seed_time - INTERVAL 55 MINUTE),
  (X'01a2d609ee427669adbbe7af6acb0a01',X'01a2d609edce714ba7ed95b0ef8a8f91','POST','demo/pexels-1752757.jpg','pexels-1752757.jpg','image/jpeg',52996,@seed_time - INTERVAL 119 MINUTE),
  (X'01a2d609ee4372f1b4daaf5c22a57416',X'01a2d609edce714ba7ed95b0ef8a8f91','POST','demo/pexels-358042.jpg','pexels-358042.jpg','image/jpeg',165710,@seed_time - INTERVAL 119 MINUTE),
  (X'01a2d609ee44755ead258b5f74f6aa80',X'01a2d609ede4737e980baaafac09c916','POST','demo/pexels-1169754.jpg','pexels-1169754.jpg','image/jpeg',135408,@seed_time - INTERVAL 248 MINUTE),
  (X'01a2d609ee4570f48a7e03a1a011cf1d',X'01a2d609ede4737e980baaafac09c916','POST','demo/pexels-924824.jpg','pexels-924824.jpg','image/jpeg',54364,@seed_time - INTERVAL 248 MINUTE),
  (X'01a2d609ee4677dc868cf135c7aaad30',X'01a2d609ede4737e980baaafac09c916','POST','demo/pexels-355465.jpg','pexels-355465.jpg','image/jpeg',83620,@seed_time - INTERVAL 248 MINUTE),
  (X'01a2d609ee48759fbb25190b7d0ecff4',X'01a2d609edd673e8a202672e6bb973e3','POST','demo/pexels-1370295.jpg','pexels-1370295.jpg','image/jpeg',175226,@seed_time - INTERVAL 509 MINUTE),
  (X'01a2d609ee4973429b44442f0a8314e1',X'01a2d609edd673e8a202672e6bb973e3','POST','demo/pexels-256455.jpg','pexels-256455.jpg','image/jpeg',162861,@seed_time - INTERVAL 509 MINUTE),
  (X'01a2d609ee4a74dfbf67f3c26f39fb2c',X'01a2d609edd673e8a202672e6bb973e3','POST','demo/pexels-2908984.jpg','pexels-2908984.jpg','image/jpeg',121438,@seed_time - INTERVAL 509 MINUTE),
  (X'01a2d609ee4b733daaad919eaf6def2a',X'01a2d609edd673e8a202672e6bb973e3','POST','demo/pexels-3747468.jpg','pexels-3747468.jpg','image/jpeg',83472,@seed_time - INTERVAL 509 MINUTE),
  (X'01a2d609ee4c7773a5f92bc0b39509b9',X'01a2d609edeb70b1b5e5a682e61e16bd','POST','demo/pexels-164860.jpg','pexels-164860.jpg','image/jpeg',62869,@seed_time - INTERVAL 1178 MINUTE),
  (X'01a2d609ee4d77c4a2e3c4507a054104',X'01a2d609edcc71aeb9ad416de5ad5f67','POST','demo/pexels-2582937.jpg','pexels-2582937.jpg','image/jpeg',203928,@seed_time - INTERVAL 1702 MINUTE),
  (X'01a2d609ee4e73cb89a2971651c90a3f',X'01a2d609edd27035bd0f9cedfe8713da','POST','demo/pexels-1587927.jpg','pexels-1587927.jpg','image/jpeg',31502,@seed_time - INTERVAL 2052 MINUTE),
  (X'01a2d609ee4f7243a5b0386f79d3a55f',X'01a2d609edd9772b90eadd8dfd74d9fb','POST','demo/pexels-209977.jpg','pexels-209977.jpg','image/jpeg',174703,@seed_time - INTERVAL 2967 MINUTE),
  (X'01a2d609ee50718c9b7bf87f3365800e',X'01a2d609ede372e6ac944653ff12f19e','POST','demo/pexels-931177.jpg','pexels-931177.jpg','image/jpeg',309482,@seed_time - INTERVAL 4799 MINUTE),
  (X'01a2d609ee517508b4a2379f4f8555d2',X'01a2d609ede372e6ac944653ff12f19e','POST','demo/pexels-3910065.jpg','pexels-3910065.jpg','image/jpeg',117779,@seed_time - INTERVAL 4799 MINUTE),
  (X'01a2d609ee5371a2af872d79896f0c33',X'01a2d609ede57423bae1b63c8fef1fb5','POST','demo/pexels-459225.jpg','pexels-459225.jpg','image/jpeg',70377,@seed_time - INTERVAL 6023 MINUTE),
  (X'01a2d609ee54733ea61cb63add1809ce',X'01a2d609ede57423bae1b63c8fef1fb5','POST','demo/pexels-2217365.jpg','pexels-2217365.jpg','image/jpeg',401903,@seed_time - INTERVAL 6023 MINUTE),
  (X'01a2d609ee5574debf511a148960b7ee',X'01a2d609ede57423bae1b63c8fef1fb5','POST','demo/pexels-1064162.jpg','pexels-1064162.jpg','image/jpeg',128823,@seed_time - INTERVAL 6023 MINUTE),
  (X'01a2d609ee5672aaaf3418b30928be43',X'01a2d609edd577429fc65b0d484354fd','POST','demo/pexels-258395.jpg','pexels-258395.jpg','image/jpeg',81508,@seed_time - INTERVAL 15401 MINUTE),
  (X'01a2d609ee5775bebcbbe28d55da5941',X'01a2d609edce714ba7ed95b0ef8a8f91','POST','demo/pexels-110501.jpg','pexels-110501.jpg','image/jpeg',48083,@seed_time - INTERVAL 21531 MINUTE),
  (X'01a2d609ee58773ea2a3e82c28bfa130',X'01a2d609edcb772e9ce66bd8403ac105','POST','demo/pexels-733857.jpg','pexels-733857.jpg','image/jpeg',42147,@seed_time - INTERVAL 24014 MINUTE);

UPDATE user_profiles p JOIN files f ON p.user_id=f.uploader_id AND f.purpose='AVATAR'
SET p.avatar_file_id=f.id;

INSERT INTO campus_verifications(id,user_id,real_name_cipher,student_number_cipher,student_number_hash,school,department,evidence_file_id,status,reviewer_id,reviewed_at) VALUES
  (X'01a2d609eebb71e0a42fe01b91f0b7a0',X'01a2d609edca720f87b0a7b59f575e94', 'wVKMBKooMiSL4swgnhmq6Co2niPh5-DPE0577KDF71m0ymtFPoBJOUw', 'ZdYkDwQVv6PwgkonEmdimCyOnd83q3tiljPA2nToM_D68SssgdE', 'c5af579d65ace46299f4e376fcca2a44d04d9123f0cf5a80fc7763d5d9bc5ecd', '示例大学', '软件学院',X'01a2d609edfb7631b93607b8d2842370', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eebd741f88e9cc88108dfb0c',X'01a2d609edcb772e9ce66bd8403ac105', 'gw1u6j_hEDWgscixL8oChUyS_ODSkic_TQ_FpJryjTSyeftn2cNemrg', '8qrTEGUmUfZbMGNqLdJiaQlumrba7ln7FaqIFSE5LG3X1Zqo6sk', '1f0f8d49e6c31fa420e17d98b65388d912db78069ebe38bc67f1b217c2800024', '示例大学', '软件学院',X'01a2d609edfc70bd99a04f4075e89afc', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eebe72e096ebe242376ccd5b',X'01a2d609edcc71aeb9ad416de5ad5f67', 'J2yIyBzafHV9cdEx1Ib-7OARMz0aSHe3WSid0ZkWE6nx-TFb7wBfso4', 'Yd6jSqGKUS_Aot-u9EfigH70Zrp_khuMJjU5fNG1nupdxwaVGCY', 'e5e73cfea28df2c8a8cca28b818b0ca8558054cc3d4307b883da5a9607dc3584', '示例大学', '计算机学院',X'01a2d609edfd70acb825547041295e18', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eebf757ebe03e124a6174d7a',X'01a2d609edcd72a3bdfa8bde4bbb63fa', 'eI1GqoWWTZza-YfTzmgxDPT4RFph4bXL411vD9FjJE97-gwvvKxD-gw', 'D-Dv5_a0VHWpVH6e5w_JS5poW7FdgQJoNV0G43p1sDBIUyn0we8', 'b16b92d0bf8b611c195bd42bc1688affce2ff737fad443fe7b5616ebcc8cf26b', '示例大学', '商学院',X'01a2d609edfe70bfa47db33ec4254e92', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eec076bfaa644f8c313e2eba',X'01a2d609edce714ba7ed95b0ef8a8f91', 'SJEoj-8cz23j5obRhg_Cogj5VnYGIv41KthLKSHTYg1iidXZh5Ukf2A', 'vkWJDqDYS44YOOvWcSorkNb3ogJRFP-Kt_vAGuYcm_xsTv5dCco', 'e12fdff6ea4a01917119d0997071336a0c7d73e3fa6b6b1fbbaf4cb9eaa308dd', '示例大学', '新闻传播学院',X'01a2d609edff74ce8c02094a2767fdc8', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eec17024be1f04c7d4682cc3',X'01a2d609edcf755993a4f174eb820003', 'm5Qq2CkHt4hJQ5qbBOtuStZ77IYtNEAXO10NL7zaX7c9926kLcfIkeo', 'AIz-Gdkhl2uXlk7FEXFqlZCFMsyyiN_gpk3q_xbFAeEoq9khc38', '0393371f2d8c344e0b453c17c986f554727e8662049ede25a58cfdaf8334bee4', '示例大学', '物理学院',X'01a2d609ee0072b59d1379c26c95c415', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eec2774797b03fef3ce227ab',X'01a2d609edd07742bfba8857867d0ebc', 'b49g93s1-Ao_hRl3pWJPeFULw3GsvW6dx-WnAIU256a5ibvAj-xTTTo', 'M7rFmOFHibXzSEKWQBj3hsf1D7wplx98fcUzcqwYIXU24IJ-vkw', '35545416e94703754740afb92a712b7eb7d6d2e2588d4762f5d7d8e8357923f7', '示例大学', '医学院',X'01a2d609ee0176f6bd9d81a346d27407', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eec37052984b65a728f6451a',X'01a2d609edd27035bd0f9cedfe8713da', 'V4hDKy2bRdLHTSHMZfLEoRJykhtN7_BQNQUuOEnEPCFI_F80UDuzRC4', '71SNDNAiU72nBytv4DFfjKfwFDsFe_6iEs5glSJnWIVdFT4qWSs', '45faae0e1784d032d9644a084281600bdbcc50846026e2bd213a858ee3e423c7', '示例大学', '外国语学院',X'01a2d609ee02715f8f65f57dbd58af2e', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eec47275996feeb08bc28949',X'01a2d609edd37214b8d062bfb14b5198', 'tkkIaN3dloO4zOOLsZn828WBrGjH3KAUYfk3ijpCsiqC9y9hLr4wpjU', 'xJVRSAD6iGW4ll6Qxze5Mz6xpXSsU5ye4Q5k-lz9hOpPitg4xhM', 'c8d230abb125b6bb690977f7522200610dc0ff5bdef71078dc9245a636a6a3e1', '示例大学', '地理与海洋科学学院',X'01a2d609ee047345b438ae13698d9acc', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eec5720394b9d5f858ed496c',X'01a2d609edd47098aad9111a56a9dbcf', '-MIiI1oVAst761M6e-Ppm3FOuWXe98sLcOSiMCq7_KkCKNvAy4CCb3dL', 'DKNm4pFuE_T0GJfD6ovOsUgsOFii6fsMFchwKolSGlq8ozSDj-I', '7ddb78d4df17b21836ebd0e7edb07303e74a6f5b53ffefc677d619fb2b9b7f15', '示例大学', '文学院',X'01a2d609ee05767ab7d45836fdb5e987', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eec77590b176d8510cb43dbe',X'01a2d609edd577429fc65b0d484354fd', 'gC4zgQ_5o7v9I9PU0p6qnzGDmFCJRNyeVaY_qJLnYHpFJpAiPTQkz5p2', 'azfHSQVfPzfTyf0eXa0PkuskbrHeePO8mNV8fVuqP6bYyrruA90', '2d5d9b2981bdb5ae0ca8901e5f9c0f581d4cdf7395c8a40fb259be2d5bd8f2b2', '示例大学', '法学院',X'01a2d609ee067138b4fd6a20fd984293', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eec870498bea474f2ae9b4e2',X'01a2d609edd673e8a202672e6bb973e3', 'iOhiIv4u-FGuHwx8i0wg5XHMaSRVKTz9ymBeVCWw4zLEbR1EUrrVbg-4', 'YOBei1bpMmJqjTxIIvWbXtf-c8Y1skox3Y4oM-A6Jwvm0AMqqEE', 'ffafca18535251ba2ab7038eaa1ee8b93423951b302039f8ddf23b46174847e9', '示例大学', '环境学院',X'01a2d609ee0771908e2711cc8127b644', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eec971198461526fb0e78d08',X'01a2d609edd775b38f1747b47a948533', 'bmjehMAqu3P9GUg6mX1Me4PVXnsHapnDWvCF_vGjzKr80DvpU8HuVicw', 'QNWypN0ln4Z6z8IJ02GDP8NNf8NIRtW6EgO9jemMVdQGmBPokuw', '0d8228504bcd77f2f634fcec320a84de51c07771a6d88069b9240c4718c72e0c', '示例大学', '工程管理学院',X'01a2d609ee0871ec87b7bcfa713cd447', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eeca7710919d51607f95844c',X'01a2d609edd876888ebb8fe101ee7786', 'WvvigMrSakwfq-2EcbNCwbLOY5soOoMcnHjDVQBWVw7blNAWH46yZI4i', 'E12WPd6bkHsxw7d-dKmOyhVrKUP9kJQFkylMfx9tFivcf842iV8', 'dfa8b3d80cf491bd3cf0a4344413f01fdbb5d7e2519f97881be614fe6f34655e', '示例大学', '历史学院',X'01a2d609ee0973b2a34ac75af2b3cb72', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eecb74839342a13cc37cf73e',X'01a2d609edd9772b90eadd8dfd74d9fb', 'kp9HfpXAFei-vaF_ajJNMqcEAfUZxw4mo_zZU8EKi1Q94SCrArV-dm21', 'ZMBIl6CoDDMxyCg3S7IHw8Whlsy0G6dRLhd4quGkeczYuWG9_MM', '09cfe2f1fe613e973e52183df24d3a59ccd3ce1e4f7bf7996a4aea68f6dabd49', '示例大学', '数学学院',X'01a2d609ee0a7773accfd36510b5d961', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eecc75bf8e897f719b0a6be7',X'01a2d609edda7784905a5fc48f0a0f1f', '5_VFTf1jAzxXUi6Ic8EJSMssbjFmLiCuM_yaH4O-e-dr0ornVhkfmNhT', '8VeY5iYpaix2z3X1Q8C76O9Q9vvgPL5pomggFOSr-vCdmrQGT8w', '18b3a162775fe247643ab89599333af949698b2c20b8700f5dcbb3d9b506a87b', '示例大学', '化学化工学院',X'01a2d609ee0b7271ba5effa46a44d3a2', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eecd704ba1aa052509000631',X'01a2d609eddc728083fdc9a8a55948b4', 'Q7Ggu7hgOyyna8UWSgwTBG_z_-Hsg5H-JsqB14U9xUkzhXr8tDuakYy9', 'P1Q-XaMwrmSGXx7nVV6fvKDMk9sVNYwivFbsicSGKPMDsUhmx0I', '58d5eaf563af76888ab2343941e187bd18b242ef920936467ec5dfda60e3ca16', '示例大学', '人工智能学院',X'01a2d609ee0c75b68eadcfa9a6cb16d1', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eece725f9370f748f5eaef56',X'01a2d609eddd7055b5ecd0a6e057dffb', 'lmPzSSB-ZdyBzis846HZ3vCOkV4fm5p6yAXFT9uTuNERXhxxIyWNWBAn', 'x0ZlAz9HRu6mgF2YzD09Ak-iyL3T_mURpzFfWgXbqrgZZ5e8MqQ', '39093e72c7f3952610959ed97b15d31a4c2c695e1512095fa0631ffeb816b3ed', '示例大学', '社会学院',X'01a2d609ee0d75478e428fba02c482a2', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eecf75ca9cb408d428415dd3',X'01a2d609edde715a9a8ade6de8934529', '0awtdUDHRRIvXshpDfXpfMoA-vVD4MVlwkj0UPDUjY5x-z3MxHL9hpQA', '-mG74tBTdeGS0bqUhoofk1af37r78Cbl7DRB8vV1fwXd8B_zKWQ', 'e8c169b47d3abfec7a8d1ce48e5f6c8b78b2866c10d3a431ab490da4efb04233', '示例大学', '生命科学学院',X'01a2d609ee0f70409b78d1d8e95ea184', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eed07290ac51cfde5fa88ec6',X'01a2d609eddf7751813326b68f2ea113', 'r2mIQD74562p9zXpsggPRWqJ3jR2N_T-IwBsFpSqOiW_9uobL87WMwxK', 'Y9BpEglz5otXIrCtVH9Baqq1cYhTFjf1TCbyhw6TaCAIlwXyfKg', 'cf02f84f2029416791dc6db13e43fb55146ba2ef68998ffa690629989bbf0683', '示例大学', '哲学系',X'01a2d609ee107003be4057cd1588940e', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eed27526812be33cc9475b7d',X'01a2d609ede07077b1faed0636794008', 'A6B-jUYq8oXt_gOz-0RMKn2Rw_UIY7-XzXFWBeXlb9spLbCWvyLq-KKW', 'aFxLpt7RqR13K4UD-u2Hol7eTYO1xohr_sDX23KQVgX1yNUPy2I', '12ad8f2f3cb22ae48ace587927385e475504fbca10c9c191786fa1b48d821523', '示例大学', '建筑与城市规划学院',X'01a2d609ee117237a67b0569b3a0add5', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eed374ef9ce89ac8e8074ec7',X'01a2d609ede172f2b802a75a384c9b3d', 'LF0vGjLp847_vut3nOilkM0B9Bb40uqxTuYTj0kek0gKT96l3--51yot', 'c0As3DTZQ1iUAQgsOiYZrLzw_iYbRj1o2vpeLQreqkRKvR-X3os', 'e3e56039c71ca2c3c6b6ba9a85bc815d640cc4004a5402d1ff762854a582f0dd', '示例大学', '电子科学与工程学院',X'01a2d609ee1273fe8e3c34ccd17201c3', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eed47758bade62d8189c97af',X'01a2d609ede2775fb28c6330238e32be', 'o7dXfBg1y9XaVsZyHMRJ8WG1QI6TTT06Ez0qognHXXk6fyk6rDHD3LNI', 'xA2xyor8fNbq1IwFTQtN_Eb-0kGXNGxulmmL0dGrKW-DrPblwJs', 'dd3a523abecb31dc522716270fee84ba5c74b67fb125c4bc8f02191a76263f1b', '示例大学', '教育研究院',X'01a2d609ee1376c882ec840e64bf0f47', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eed57067b9f7e2942933d0a4',X'01a2d609ede372e6ac944653ff12f19e', 'F7TAY4a4KZWbXgi7vA9Im2KnDU6Aeqv7dWffxSRs8du1IBFDrF2sdcf2', 'o4VHYkFqBYxCRUnTf02hG5z0h4OJYfWTdkvRntWCO6qNQTMZU1A', '577c36fda2142680c3254dcf33de2015b7de520a9f6fa40fc5d99a5ae1742e2d', '示例大学', '国际关系学院',X'01a2d609ee1471b7bc859c0216e98436', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eed67241aa514e2ad9d3055e',X'01a2d609ede4737e980baaafac09c916', 'AjTVu_q5a1D9MexOR-yii2iIMkFNae6-ZN7mmGPNsAIw3prkEVbDLBDw', '1wI6wsyqZIF5GE-wQ-kRglt_OBk0tq2bQCJWCkULRg6gkIfraBk', '0cda3d9131fbb745dad5b40c4ff826b2b979303a6aed4c918ab3c40f270c6405', '示例大学', '天文与空间科学学院',X'01a2d609ee1571bc8bdf85b782038318', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eed777b88ba23c887a552cee',X'01a2d609ede57423bae1b63c8fef1fb5', 'h-a6VYVD4U2tB5UExC-KIYmubh3PPXGTNb2toJwUrdSbeyAl6ytTkgB5', 'Hck35UKtNNtTimgkps2Y87pk7k6RYIEoXim6kMjDDxqnZ_XT3lw', '27c8f96ef659811235a8de37e9bc5f603a1f22dcd5c71fc14d40058eeaffb304', '示例大学', '管理学院',X'01a2d609ee167362acaed8e06f5cfdd4', 'VERIFIED',X'01a2d609edca720f87b0a7b59f575e94', @seed_time - INTERVAL 29 DAY),
  (X'01a2d609eed8748e83c3f8e9c08a1f8f',X'01a2d609ede7775a809cbb9ad71a9956', 'lNwvFi1Yq2qon5aXiys0HwxenNLWg-1-PvMsIEDfv4cqBgPSbHBaYdB7', 'Wr8jWbcd9IGHRiqEi0CdCKSF8sB5ixhsgzXg8ubPncBvHqj7d1Y', '24c7d84077b6c3568d5ed88ec43acd0ca3c36545b93b277b9f1c8cbefaeec830', '示例大学', '软件学院',X'01a2d609ee1877c0a289900851eae587', 'PENDING', NULL, NULL),
  (X'01a2d609eed9735ea5294b037842769d',X'01a2d609ede87490993ae3633227b7a7', 'd63759tUnUWW24wqh-QyJUa3TD99RonqrmG40UxuqQK01U1_JO_R7C7Q', 'j16JygD0sBMgyjHu4nxyGybWfV6h8pfBUaGES_VrpdfOZgs_mps', '951a116929586015b406ef61dee4f6787cce6b3c58c849ea72795b35f1eb7d6b', '示例大学', '商学院',X'01a2d609ee19744781be2d1fd58b4036', 'PENDING', NULL, NULL);

INSERT INTO campus_verifications(id,user_id,real_name_cipher,student_number_cipher,student_number_hash,school,department,evidence_file_id,status,reviewer_id,reviewed_at) VALUES
  (X'01a2d609eeda73f1b6218ac01f4ef0a0',X'01a2d609edeb70b1b5e5a682e61e16bd','Rl6nRLMBHAdu1HyWUaMsN6_uDyGrrB18c_7GO9gvAv9RYSpMhQ','c1yc5cesOhtOi1BqmlUkFZTJUEbI9BOw_j4gZBDpDvrH71r6eetrXw','948cd06282577826216d9596c7253cd2558b5c9d0b72b77f9bb77473cff9710d','示例大学','艺术学院',X'01a2d609ee1e740ca73358ad15a4317d','VERIFIED',X'01a2d609edca720f87b0a7b59f575e94',@seed_time - INTERVAL 696 HOUR),
  (X'01a2d609eedc76f38a2813a0ce5cd043',X'01a2d609edec74b9bb90068f7afd5af8','2K7EXgaTKSjoFfczAf-NT_rblNKDBq20N1bEvcmhvP2xBg','eYO15X3M1OO3W-Fo453ivQytUg_xjcHyNzOtKov5as5DyiZiQxti4g','edddcef37dc365eea0dbb184d76c969935369e8c6028ae14b07f73877fdd569b','示例大学','智能科学与技术学院',X'01a2d609ee207082975ae613a06e03f6','VERIFIED',X'01a2d609edca720f87b0a7b59f575e94',@seed_time - INTERVAL 696 HOUR),
  (X'01a2d609eedd71ffa1c292079ec11fd9',X'01a2d609eded710888559b5ce85556d8','N3PowSpjirvvRrRdxIrjsVvh0V6IPAzGMdQqUWEJ5U8oeK-cUw','EQJACAj_RFb4KtgY3xwyntXqrdIh9pGQJu2EDOVoWB8EKTUJDLjd6A','db12fd7a6fc62ada662df18bd5394f58f24b97a6f2bac4f8d51be4c0c2034fca','示例大学','传媒学院',X'01a2d609ee21779abf46fba5480371a4','VERIFIED',X'01a2d609edca720f87b0a7b59f575e94',@seed_time - INTERVAL 696 HOUR),
  (X'01a2d609eede74a5b7ceba9a116fa712',X'01a2d609edee72fe9b4d9564a7f6437b','B52m-OAAh-03knA1B2Pb9dHDNtBpKGSw5MSmDYNkCxauJg','3c7a1U4kE-i1-6HrgSURqsDg2wEuVGg-09uJvmgne7-rAEnqAlTd9g','6e01a33ead45d6754284b34cfa4e3e9012f8947f18e62c3e6e07107c9aaa8068','示例大学','集成电路学院',X'01a2d609ee22767daf8560ae66be6a9c','VERIFIED',X'01a2d609edca720f87b0a7b59f575e94',@seed_time - INTERVAL 696 HOUR);

UPDATE campus_verifications SET status='REJECTED',reviewer_id=X'01a2d609edca720f87b0a7b59f575e94',reviewed_at=@seed_time - INTERVAL 6 HOUR,
    reject_reason='证明照片右侧被裁掉了，学号最后两位看不清。请补拍完整卡面。' WHERE id=X'01a2d609eed9735ea5294b037842769d';
UPDATE campus_verifications SET created_at=CASE status
    WHEN 'VERIFIED' THEN @seed_time - INTERVAL 30 DAY
    WHEN 'REJECTED' THEN reviewed_at - INTERVAL 1 HOUR
    ELSE @seed_time - INTERVAL 3 HOUR END;
UPDATE user_profiles p JOIN users u ON u.id=p.user_id LEFT JOIN files f ON f.id=p.avatar_file_id
SET p.created_at=u.created_at,p.updated_at=COALESCE(f.created_at,u.created_at);
UPDATE files f JOIN campus_verifications v ON v.evidence_file_id=f.id SET f.created_at=v.created_at;

INSERT INTO posts(id,author_id,title,content,status,comments_closed,created_at,updated_at) VALUES
  (X'01a2d609eedf74c4bfaed947a90a764d',X'01a2d609edcb772e9ce66bd8403ac105','杜厦插座图，蹲一个勘误','靠窗最里面那个我插上不充电，换了一根线也不行。画了下我这几天坐过的位置，没标的就是没试过。','PUBLISHED',1,@seed_time - INTERVAL 7800 MINUTE,@seed_time - INTERVAL 7800 MINUTE),
  (X'01a2d609eee076b4846fcdb152c6514d',X'01a2d609edd47098aad9111a56a9dbcf','出《现汉》上下册 18','黄廖版，书有点开胶，笔记集中在语音那一章。四组团自取。更：两本都出了','PUBLISHED',1,@seed_time - INTERVAL 581 MINUTE,@seed_time - INTERVAL 581 MINUTE),
  (X'01a2d609eee1741bbc1d84319631e0d9',X'01a2d609ede2775fb28c6330238e32be','想问下评教的文字部分老师看得到吗','老师下学期还教我们班，感觉一说那件事就能猜到是我','PUBLISHED',0,@seed_time - INTERVAL 351 MINUTE,@seed_time - INTERVAL 351 MINUTE),
  (X'01a2d609eee273af9bfd29869c9564b2',X'01a2d609edd673e8a202672e6bb973e3','冬至包饺子缺个人管签到','我得去后厨了，有没有自己也报了活动的可以提前来十分钟接一下门口','PENDING_REVIEW',0,@seed_time - INTERVAL 225 MINUTE,@seed_time - INTERVAL 225 MINUTE),
  (X'01a2d609eee37516b039198805fb5921',X'01a2d609ede7775a809cbb9ad71a9956','考完408的大家都在干嘛','有没有人跟我一样还没对答案的','PUBLISHED',0,@seed_time - INTERVAL 29 MINUTE,@seed_time - INTERVAL 29 MINUTE),
  (X'01a2d609eee4765898992cdda13edcfb',X'01a2d609edda7784905a5fc48f0a0f1f','科大热学A那份自编卷','https://icourse.club/course/23764/
搜「以下是笔者」，有卷子和参考答案。点下载要登录，有科大账号的可以去看看。','PUBLISHED',0,@seed_time - INTERVAL 19 MINUTE,@seed_time - INTERVAL 19 MINUTE),
  (X'01a2d609eee67613849a158bc91e7b6d',X'01a2d609eddd7055b5ecd0a6e057dffb','NotebookLM出的选择题','选最长的能对个八九成吧。。。大家也是这样吗','PUBLISHED',0,@seed_time - INTERVAL 33 MINUTE,@seed_time - INTERVAL 33 MINUTE),
  (X'01a2d609eee77178b2b138c5dbccf8af',X'01a2d609edf376199ccccd14d4d10cb6','四级抽到月老的进','你们月老怎么翻的 我写的the old man on the moon 能给分吗','PUBLISHED',0,@seed_time - INTERVAL 615 MINUTE,@seed_time - INTERVAL 615 MINUTE),
  (X'01a2d609eee872f39f8b7d1d1d544cbf',X'01a2d609edec74b9bb90068f7afd5af8','学术人格的作品说明有人交了吗','通知就写了一页以内。你们是横着放一页ppt还是竖着的A4啊，竖排我那两张截图里的字完全看不清','PUBLISHED',0,@seed_time - INTERVAL 41 MINUTE,@seed_time - INTERVAL 41 MINUTE),
  (X'01a2d609eee97050baa4c07f9b671343',X'01a2d609edf473a1a418c156204c4aff','150一天通勤单程一个半小时','实习，班车七点就得上，五点半下班。说是有转正机会但是没说比例。只拿到这一个offer，去不去啊','PUBLISHED',0,@seed_time - INTERVAL 148 MINUTE,@seed_time - INTERVAL 148 MINUTE),
  (X'01a2d609eeea7284a2017b2ca8ff8d80',X'01a2d609eddf7751813326b68f2ea113','周一第一节随堂考，进门还有人不知道','群里问能不能帮他把书带过去。我说闭卷啊，他说啊？','PUBLISHED',0,@seed_time - INTERVAL 283 MINUTE,@seed_time - INTERVAL 283 MINUTE),
  (X'01a2d609eeeb708a9b20f22e9e400972',X'01a2d609edcc71aeb9ad416de5ad5f67','DeepSeek Flash 1214','这版怎么这么费token。。有人对比过更新前后吗','PUBLISHED',0,@seed_time - INTERVAL 174 MINUTE,@seed_time - INTERVAL 174 MINUTE),
  (X'01a2d609eeec72ab8d5baa2113b80ce6',X'01a2d609eded710888559b5ce85556d8','浦口有卖荠菜馅水饺的吗','rt 想吃荠菜的 有无推荐','PUBLISHED',0,@seed_time - INTERVAL 837 MINUTE,@seed_time - INTERVAL 837 MINUTE),
  (X'01a2d609eeed703c80d95cc7c9f4fdce',X'01a2d609ede57423bae1b63c8fef1fb5','仙林出考研家当 书都不要钱','张宇1000题写到一半，肖四肖八画得比较花。坐垫8，折叠书架5，那个特厚的透明笔袋谁来拿都送。太沉了自己来三组团搬哈','PUBLISHED',0,@seed_time - INTERVAL 415 MINUTE,@seed_time - INTERVAL 415 MINUTE),
  (X'01a2d609eeee76549b777f7af3fbec6a',X'01a2d609edee72fe9b4d9564a7f6437b','大作业真的有必要做rag吗','就七个pdf，加起来也就四万多字。我们组有个人一直说直接塞进去就行，我主要怕验收的时候老师问那你们干了啥','PUBLISHED',0,@seed_time - INTERVAL 291 MINUTE,@seed_time - INTERVAL 291 MINUTE),
  (X'01a2d609eef07755ab6ae0958803d5a6',X'01a2d609edcd72a3bdfa8bde4bbb63fa','鼓楼跨年蛋糕还差两个人','想订个六寸的，图是给店里看的参考，问了一下做不了一模一样的。31号晚上南园分，四个人一人二十多','PUBLISHED',0,@seed_time - INTERVAL 715 MINUTE,@seed_time - INTERVAL 715 MINUTE),
  (X'01a2d609eef1752c92cdc7307513532c',X'01a2d609edef74eebf5c21c15f13b228','仙林有考完研出书架的吗','想要那种能调角度的，放得下摊开的王道，最好有夹子。三组团附近我去拿','PUBLISHED',0,@seed_time - INTERVAL 1800 MINUTE,@seed_time - INTERVAL 1800 MINUTE),
  (X'01a2d609eef270bdb52b92441c07d42d',X'01a2d609edd27035bd0f9cedfe8713da','下学期课表是不是要等考试考完才看得到','想提前跟实习那边说一周能去几天，我最后一门在一月六号','PUBLISHED',0,@seed_time - INTERVAL 311 MINUTE,@seed_time - INTERVAL 311 MINUTE),
  (X'01a2d609eef3715394aed2c6071c5356',X'01a2d609edd9772b90eadd8dfd74d9fb','求线代往年卷，最好有回忆版答案','群文件那份到第六题就没了，我一直以为只有六道题，今天才知道背面还有','PUBLISHED',0,@seed_time - INTERVAL 650 MINUTE,@seed_time - INTERVAL 650 MINUTE),
  (X'01a2d609eef474ab8a2c131445007e58',X'01a2d609edcf755993a4f174eb820003','后车筐 10块 已出','黑色铁丝网那款，带俩卡扣，买菜用过一次。车卖了居然把筐忘了','PUBLISHED',1,@seed_time - INTERVAL 695 MINUTE,@seed_time - INTERVAL 695 MINUTE),
  (X'01a2d609eef57663843eb037a51e11e1',X'01a2d609edf275dfb36a93820924b262','Steam冬促你们买了啥','想买一个每次能玩十五分钟就停的。别推文明了，上次开一把出来早饭都没了','PUBLISHED',0,@seed_time - INTERVAL 482 MINUTE,@seed_time - INTERVAL 482 MINUTE),
  (X'01a2d609eef672a5be25dd8278a02423',X'01a2d609edd673e8a202672e6bb973e3','评教别等到所有课都考完','刚看教务处通知，哪门出成绩哪门就关。我那门上个月就结课了，还好赶上了','PUBLISHED',0,@seed_time - INTERVAL 305 MINUTE,@seed_time - INTERVAL 305 MINUTE),
  (X'01a2d609eef770e4851b4d473f72db74',X'01a2d609ede87490993ae3633227b7a7','大家一个月花多少钱在ai上','学生优惠快到期了，想问下文科生有必要自己续吗，平常也就读下论文偶尔跑跑stata','PUBLISHED',0,@seed_time - INTERVAL 145 MINUTE,@seed_time - INTERVAL 145 MINUTE),
  (X'01a2d609eef97206b63bf242d0ff182a',X'01a2d609ede172f2b802a75a384c9b3d','拔掉串口温度还一直是25度','大作业用 Codex 改了串口，断开以后程序也没退出，界面一直停在最后一次的数。我截了下日志，后面没收到数据怎么还在刷新啊','PUBLISHED',0,@seed_time - INTERVAL 861 MINUTE,@seed_time - INTERVAL 861 MINUTE),
  (X'01a2d609eefa73b094bd124d0cd512aa',X'01a2d609edeb70b1b5e5a682e61e16bd','有人试过拿 Lyria 4 给自己的歌编曲吗','哼了两遍副歌进去，吉他铺得很好，结果第二段给我换了个调。想找个会扒和弦的听一下','PUBLISHED',0,@seed_time - INTERVAL 151 MINUTE,@seed_time - INTERVAL 151 MINUTE),
  (X'01a2d609eefb75ef99cbb698a31ee51e',X'01a2d609edd876888ebb8fe101ee7786','复联5 看完能不能忍到下周再换头像','舍友怕剧透把群都屏蔽了，打开外卖软件取餐发现楼下有人在大声讨论结局','PUBLISHED',0,@seed_time - INTERVAL 1438 MINUTE,@seed_time - INTERVAL 1438 MINUTE),
  (X'01a2d609eefc70739e35c242b44145f1',X'01a2d609edde715a9a8ade6de8934529','明天仙林骑车也要绕行','保卫处的图放下面了。考试这两天早上六点半到下午六点，去仙一仙二的先看一下封闭范围。
https://bwc.nju.edu.cn/01/31/c64525a852273/page.htm','PUBLISHED',0,@seed_time - INTERVAL 3360 MINUTE,@seed_time - INTERVAL 3360 MINUTE),
  (X'01a2d609eefd770787633be7bcf880ce',X'01a2d609edf5740b8c1f54501073fcfd','有没有人跟家里说已经考完了以后反而不敢接视频','我妈只是想问我晚饭吃了啥。我在对话框里打了删删了打，最后发了张砂锅的照片','PUBLISHED',0,@seed_time - INTERVAL 740 MINUTE,@seed_time - INTERVAL 740 MINUTE),
  (X'01a2d609eefe73428b2535f10678cbd2',X'01a2d609ede2775fb28c6330238e32be','有人在实习工位上练试讲吗','中午趁会议室没人进去试讲，讲到同学们看黑板这句话的时候，屏幕亮了，对面分公司连进来了','PUBLISHED',0,@seed_time - INTERVAL 2516 MINUTE,@seed_time - INTERVAL 2516 MINUTE),
  (X'01a2d609eeff75d2997188d603b63c32',X'01a2d609edd577429fc65b0d484354fd','考完才发现上个月收藏的秋招链接全灰了','法学生，没过法考，想投南京这边的合规岗。现在是继续翻补录还是等年后春招','PUBLISHED',0,@seed_time - INTERVAL 410 MINUTE,@seed_time - INTERVAL 410 MINUTE),
  (X'01a2d609ef0070dcb7bf7c08f316d58c',X'01a2d609ede07077b1faed0636794008','建筑馆谁有白卡纸','模型做成图里这种全白的，屋顶差一块，想要1mm厚的，20×30就够。现在能来取','PUBLISHED',0,@seed_time - INTERVAL 1187 MINUTE,@seed_time - INTERVAL 1187 MINUTE),
  (X'01a2d609ef0171a4a1e3183543945b20',X'01a2d609edd47098aad9111a56a9dbcf','想看下文科同学怎么写 AI 使用说明','课程论文允许润色，要附记录。我让它调了下引号和脚注样式，还要把十七页对话全放后面吗','PUBLISHED',0,@seed_time - INTERVAL 3390 MINUTE,@seed_time - INTERVAL 3390 MINUTE),
  (X'01a2d609ef027542b31e9f57188fb532',X'01a2d609edf17634a70e0189c7d72b6c','有人换复习提纲吗','我有社会心理学，截了一小段看下格式。按上课顺序整理的，还差最后两讲。想换本学期的传播学','PUBLISHED',0,@seed_time - INTERVAL 76 MINUTE,@seed_time - INTERVAL 76 MINUTE),
  (X'01a2d609ef0474ff87cdea471387dd95',X'01a2d609edf670b0a1d3d88cfbae1303','六级听力耳机出掉 10r','仙林 电池送你，刚考过一次。可试','PUBLISHED',0,@seed_time - INTERVAL 405 MINUTE,@seed_time - INTERVAL 405 MINUTE),
  (X'01a2d609ef05739fbce521a2aedde80f',X'01a2d609edcf755993a4f174eb820003','仙林收个科学计算器','周三用，图里这种有矩阵功能的最好，借两天也行。我拿杯咖啡换','PUBLISHED',0,@seed_time - INTERVAL 2865 MINUTE,@seed_time - INTERVAL 2865 MINUTE),
  (X'01a2d609ef0677c7897b253fa5204341',X'01a2d609ede4737e980baaafac09c916','有拍双子座的帮忙看看吗','那晚拍了八百多张，想问下怎么区分是飞机、卫星还是流星？找了两张有亮线的参考图，类似这种','PUBLISHED',0,@seed_time - INTERVAL 782 MINUTE,@seed_time - INTERVAL 782 MINUTE),
  (X'01a2d609ef07763094f08c467d27f04f',X'01a2d609ede9701b9b59c44370d19158','看到别的学校在聊淡化绩点','我大一第一学期还没出分，已经会算一门三学分从85掉到84影响多少了。你们是从什么时候开始不算的','PUBLISHED',0,@seed_time - INTERVAL 252 MINUTE,@seed_time - INTERVAL 252 MINUTE),
  (X'01a2d609ef0877c89391b1d74a02c5d7',X'01a2d609edce714ba7ed95b0ef8a8f91','元旦晚会主持人穿黑西装会不会像来答辩的','刚找隔壁借了一身，一共四个人来问我面试顺不顺利','PUBLISHED',0,@seed_time - INTERVAL 325 MINUTE,@seed_time - INTERVAL 325 MINUTE),
  (X'01a2d609ef097492932bfd6ab9ade53b',X'01a2d609eddc728083fdc9a8a55948b4','有没有不用在宿舍开一晚上电脑的办法','跑实验要盯一条曲线，第三个epoch开始风扇吵得我室友换了头睡。我是把电脑拿实验室去还是申请卡','PUBLISHED',0,@seed_time - INTERVAL 5280 MINUTE,@seed_time - INTERVAL 5280 MINUTE),
  (X'01a2d609ef0a735f97fa4a013c2faa86',X'01a2d609edf875259dce5b1329ccd116','仙林有人下国际象棋吗','棋我有。想找人当面下十分钟快棋，线上老是下着下着就切出去看消息了','PUBLISHED',0,@seed_time - INTERVAL 398 MINUTE,@seed_time - INTERVAL 398 MINUTE),
  (X'01a2d609ef0b74f4b7f2c27583d7ea40',X'01a2d609edd9772b90eadd8dfd74d9fb','断棍问题到底默认哪一种','跟室友算出来的概率不一样，一对发现第一步就不一样。图里是我们俩各自理解的切法。原题就一句把一根棍子随机分成三段，问能拼成三角形的概率','PUBLISHED',0,@seed_time - INTERVAL 1773 MINUTE,@seed_time - INTERVAL 1773 MINUTE),
  (X'01a2d609ef0c72509b37ac5f638d7707',X'01a2d609edec74b9bb90068f7afd5af8','30号西区去无锡硕放凑车','下午四点多的航班，想十二点走。两个人一个大箱子，还能坐一位','PUBLISHED',0,@seed_time - INTERVAL 1272 MINUTE,@seed_time - INTERVAL 1272 MINUTE),
  (X'01a2d609ef0d750d804b08b68b9b5359',X'01a2d609edd27035bd0f9cedfe8713da','六级国潮我全程写的 Chinese fashion','刚看完别人回忆的原文发现还有一句没翻，算了算了关了','PUBLISHED',0,@seed_time - INTERVAL 3022 MINUTE,@seed_time - INTERVAL 3022 MINUTE),
  (X'01a2d609ef0f75a0bb0cec441a270200',X'01a2d609edd07742bfba8857867d0ebc','鼓楼附近有没有只招寒假一个月的店','只想攒个下学期的房租。咖啡店问了三家都要干三个月以上','PUBLISHED',0,@seed_time - INTERVAL 2033 MINUTE,@seed_time - INTERVAL 2033 MINUTE),
  (X'01a2d609ef107677bbe0ec7184b927dc',X'01a2d609edcb772e9ce66bd8403ac105','想拿这张做个挂件','群里投票投出来的，有想要的嘛？我问下做多少个能便宜点','PUBLISHED',0,@seed_time - INTERVAL 53 MINUTE,@seed_time - INTERVAL 53 MINUTE),
  (X'01a2d609ef1173bfb0e9e89d4abd675a',X'01a2d609eded710888559b5ce85556d8','晚上十一点别点开','本来想录一期宿舍四个人轮流推荐夜宵。第一天点了这个，第二天剩下三个人说还吃这个','PUBLISHED',0,@seed_time - INTERVAL 2222 MINUTE,@seed_time - INTERVAL 2222 MINUTE),
  (X'01a2d609ef12718e921592926d5f0f70',X'01a2d609edce714ba7ed95b0ef8a8f91','篮球赛推送封面二选一','推送的横图要裁很窄。大家喜欢第一张已经进了的还是第二张卡在框上的？都是参考图，周五去拍','PUBLISHED',0,@seed_time - INTERVAL 4430 MINUTE,@seed_time - INTERVAL 4430 MINUTE),
  (X'01a2d609ef1376dda5f366c911781bf7',X'01a2d609ede4737e980baaafac09c916','蹲几个能印星空明信片的店','想印这三种颜色，第一次打样出来全黑，师傅说我手机太亮了。仙林有能先印一张看看的吗','PUBLISHED',0,@seed_time - INTERVAL 4779 MINUTE,@seed_time - INTERVAL 4779 MINUTE),
  (X'01a2d609ef1476c388a5d6679d209a53',X'01a2d609edd47098aad9111a56a9dbcf','收中国文学史第三卷 单本','书店找了一圈都要全套，偏偏就缺这本。笔记多最好，我就翻半个月','PUBLISHED',0,@seed_time - INTERVAL 6442 MINUTE,@seed_time - INTERVAL 6442 MINUTE),
  (X'01a2d609ef1573a39a24dffbdbb6bdad',X'01a2d609edd673e8a202672e6bb973e3','四张里哪张像悬疑小说封面','短篇刚写完三千字，已经开始挑封面了。别管我','PUBLISHED',0,@seed_time - INTERVAL 7341 MINUTE,@seed_time - INTERVAL 7341 MINUTE),
  (X'01a2d609ef1670229d68754db1a99a6f',X'01a2d609edd37214b8d062bfb14b5198','送山地车挡泥板一对','后面是图里这种短的，装在座管上。有一道裂纹，螺丝还在。要的骑车来东门试下，合适直接装走','PUBLISHED',0,@seed_time - INTERVAL 1325 MINUTE,@seed_time - INTERVAL 1325 MINUTE),
  (X'01a2d609ef18715b8fcc392ea09b994d',X'01a2d609edeb70b1b5e5a682e61e16bd','想搞次整张专辑从头放到尾的听歌会','不切歌不聊歌，听完大家就走。第一场我带唱机，有想来的吗','PUBLISHED',0,@seed_time - INTERVAL 11800 MINUTE,@seed_time - INTERVAL 11800 MINUTE),
  (X'01a2d609ef1971658fe40e7236b941e0',X'01a2d609ede172f2b802a75a384c9b3d','晚会调音台临时换人了','有玩过这种模拟台的吗？现在人声一推上去就啸叫，明晚彩排想找人帮忙听下。图是类似的，具体型号明天去看','PUBLISHED',0,@seed_time - INTERVAL 2821 MINUTE,@seed_time - INTERVAL 2821 MINUTE),
  (X'01a2d609ef1a72ebb1a99b0723214ddd',X'01a2d609edcc71aeb9ad416de5ad5f67','寒假回家主机怎么带','机箱包装找不着了，宿舍到家要倒两趟车。想拆了只拿几个贵的走','PUBLISHED',0,@seed_time - INTERVAL 5500 MINUTE,@seed_time - INTERVAL 5500 MINUTE),
  (X'01a2d609ef1b72cf967d255538615a2c',X'01a2d609edd27035bd0f9cedfe8713da','跨年想听live，南京有推荐吗','看了一圈只认识一两个乐队。能蹦起来就行，去年站了三个小时散场打不到车有阴影了','PUBLISHED',0,@seed_time - INTERVAL 9130 MINUTE,@seed_time - INTERVAL 9130 MINUTE),
  (X'01a2d609ef1c73799937b0159167a710',X'01a2d609eddc728083fdc9a8a55948b4','Claude Code怎么让它少写点注释','CLAUDE.md里面写了别加注释，刚开的时候还行，聊久了又开始每行都写。大家有用的比较好的提示词吗','PUBLISHED',0,@seed_time - INTERVAL 560 MINUTE,@seed_time - INTERVAL 560 MINUTE),
  (X'01a2d609ef1d734ba35aa75286ecd769',X'01a2d609edee72fe9b4d9564a7f6437b','苏州收两块实木边角料','图里这种小木块就行，想拿来垫显示器，两块一样高就好，长度要有十厘米。做模型剩下的我来取','PUBLISHED',0,@seed_time - INTERVAL 3409 MINUTE,@seed_time - INTERVAL 3409 MINUTE),
  (X'01a2d609ef1e730d93e5836b4a13231a',X'01a2d609edd9772b90eadd8dfd74d9fb','下周日九点约底线多球','我是刚能连续抽五六个的水平，想互相喂一会儿。不比赛，怕捡球捡一上午','PUBLISHED',0,@seed_time - INTERVAL 1537 MINUTE,@seed_time - INTERVAL 1537 MINUTE),
  (X'01a2d609ef1f7619a7155349755154e7',X'01a2d609edd876888ebb8fe101ee7786','雅思剑桥真题11到16整套25','11、12有铅笔记号，后面几本跟新的一样。鼓楼，可以单拿','PUBLISHED',0,@seed_time - INTERVAL 4613 MINUTE,@seed_time - INTERVAL 4613 MINUTE),
  (X'01a2d609ef21766b88e115288a50dc12',X'01a2d609ede372e6ac944653ff12f19e','花店能只买三枝吗','想给刚答辩完的师姐送个小小的花束。喜欢第二张的颜色，但她马上要搬家了，送一大捧感觉纯添乱','PUBLISHED',0,@seed_time - INTERVAL 9136 MINUTE,@seed_time - INTERVAL 9136 MINUTE),
  (X'01a2d609ef227751b54987d3eba162cd',X'01a2d609ede57423bae1b63c8fef1fb5','一月想去徒步，求劝退','看这些图已经在搜高铁票了。有没有对新手友好一点的路线，最好能当天回南京','PUBLISHED',0,@seed_time - INTERVAL 12884 MINUTE,@seed_time - INTERVAL 12884 MINUTE),
  (X'01a2d609ef2376fbb56f0aca6ea2ac0e',X'01a2d609eddf7751813326b68f2ea113','抄参考文献把同一本书借了两遍','老师问我俩译本有啥区别，我才发现书名一样译者不一样。现在在图书馆对着两本书找我引的那句话','PUBLISHED',0,@seed_time - INTERVAL 5270 MINUTE,@seed_time - INTERVAL 5270 MINUTE),
  (X'01a2d609ef2472db87e4d55fed5c95e7',X'01a2d609edd775b38f1747b47a948533','换完轴还是连击','拔了键帽才发现里面脏成这样，清完也没好。现在换了根线又正常了，有人遇到过吗','PUBLISHED',0,@seed_time - INTERVAL 4558 MINUTE,@seed_time - INTERVAL 4558 MINUTE),
  (X'01a2d609ef25714b843034cd8d252972',X'01a2d609eddd7055b5ecd0a6e057dffb','导师说原声再听一遍','转写稿写的是“没有压力”，录音停顿了得有七八秒才说的这句。感觉之前做的编码全得改','PUBLISHED',0,@seed_time - INTERVAL 6154 MINUTE,@seed_time - INTERVAL 6154 MINUTE),
  (X'01a2d609ef267683b76e03171022fe40',X'01a2d609edec74b9bb90068f7afd5af8','西区音乐跑的贴纸有人换吗','抽到两张一样的。想凑齐我们组几个人的图鉴，下次组会塞导师文件夹里','PUBLISHED',0,@seed_time - INTERVAL 13717 MINUTE,@seed_time - INTERVAL 13717 MINUTE),
  (X'01a2d609ef2774a2943d8af03223acef',X'01a2d609edf275dfb36a93820924b262','求能跟室友一起玩的双人游戏','最好是那种一个人掉下去不会把另一个人一起带走的。我们俩已经半个小时没说话了','PUBLISHED',0,@seed_time - INTERVAL 124 MINUTE,@seed_time - INTERVAL 124 MINUTE),
  (X'01a2d609ef2875849c2f55364fe6a024',X'01a2d609edf771faa10fda5c8cf474ff','实习面试完HR问什么时候可以答复','我以为是她给我答复，回了个您方便就好。她说她随时都行。我俩到底谁在等谁啊','PUBLISHED',0,@seed_time - INTERVAL 218 MINUTE,@seed_time - INTERVAL 218 MINUTE),
  (X'01a2d609ef29718689f00fc58ad49387',X'01a2d609edcf755993a4f174eb820003','仙林卧推找个固定搭子','图是动作参考。才开始练，卧推还在推空杆。想找个时间差不多的一起去，互相保护一下。周三周五下午都可以','PUBLISHED',0,@seed_time - INTERVAL 4690 MINUTE,@seed_time - INTERVAL 4690 MINUTE),
  (X'01a2d609ef2b72ed8d0fe42d77635868',X'01a2d609edf17634a70e0189c7d72b6c','有那种下课就能把作业交了的通识吗','不怕点名不怕早八，期末真的写不动三千字了','PUBLISHED',0,@seed_time - INTERVAL 9315 MINUTE,@seed_time - INTERVAL 9315 MINUTE),
  (X'01a2d609ef2c7145b63d3e8237593462',X'01a2d609edd577429fc65b0d484354fd','鼓楼踢小场的还收人不','大一踢过一年边后卫，现在只能跑二十分钟。缺门将也行，我有手套','PUBLISHED',0,@seed_time - INTERVAL 10336 MINUTE,@seed_time - INTERVAL 10336 MINUTE),
  (X'01a2d609ef2d74c6818c57763826834a',X'01a2d609edd876888ebb8fe101ee7786','鼓楼哪里能查到民国时期南京的街巷名','想对照一下汉口路附近以前的门牌号。网上找到几张老地图放大都糊了，校图有纸质的可以看吗','PUBLISHED',0,@seed_time - INTERVAL 7111 MINUTE,@seed_time - INTERVAL 7111 MINUTE),
  (X'01a2d609ef2e71dfa59bf85d57f279a7',X'01a2d609ede4737e980baaafac09c916','收个能调暗的露营灯','想要类似这种提手的，能挂帐篷里。拍星空的时候当个前景，最好能调到很暗，太亮的试过一片白','PUBLISHED',0,@seed_time - INTERVAL 15010 MINUTE,@seed_time - INTERVAL 15010 MINUTE),
  (X'01a2d609ef2f74f4b8f5fde196ee4662',X'01a2d609ede87490993ae3633227b7a7','你们汇报的流程图都用啥画','现在用 AI 画出来中文字能看，但连线老是乱指。想找个还能自己拖一下改箭头的','PUBLISHED',0,@seed_time - INTERVAL 3930 MINUTE,@seed_time - INTERVAL 3930 MINUTE),
  (X'01a2d609ef3071e693547def5e2d8d74',X'01a2d609edce714ba7ed95b0ef8a8f91','冬天拍花怎么把背景拍黑','校报约了一张竖图，想要这种只看得清花瓣的。借得到黑布，有必要带盏灯吗','PUBLISHED',0,@seed_time - INTERVAL 12508 MINUTE,@seed_time - INTERVAL 12508 MINUTE),
  (X'01a2d609ef317519825df1280194baa8',X'01a2d609edcb772e9ce66bd8403ac105','手账买周计划还是一天一页','今年这本从四月空到十二月，昨天拿来当数据库草稿纸了。明年想接着记，求推荐薄一点的','PUBLISHED',0,@seed_time - INTERVAL 4930 MINUTE,@seed_time - INTERVAL 4930 MINUTE),
  (X'01a2d609ef3271588ef79111c5131eaf',X'01a2d609ede9701b9b59c44370d19158','谁的收音机落在走廊窗台了','考试结束顺着人群走的时候看到的，灰的，背后贴了只卡皮巴拉。已经交给一楼老师','PUBLISHED',0,@seed_time - INTERVAL 12236 MINUTE,@seed_time - INTERVAL 12236 MINUTE),
  (X'01a2d609ef3377c8a57501835ff04ae7',X'01a2d609edf376199ccccd14d4d10cb6','琴房哪间琴的踏板没杂音啊','我想录作业，刚才那间右踏板松开就咯吱一声，录出来比最后一个和弦还响。浦口','PUBLISHED',0,@seed_time - INTERVAL 1680 MINUTE,@seed_time - INTERVAL 1680 MINUTE),
  (X'01a2d609ef3570a6882f3e2c65057008',X'01a2d609ede172f2b802a75a384c9b3d','有人寒假想一起做个小键盘吗','想试下图里这种小键盘，自己画板子打样。我手里还有一袋红轴，可以分一半','PUBLISHED',0,@seed_time - INTERVAL 6022 MINUTE,@seed_time - INTERVAL 6022 MINUTE),
  (X'01a2d609ef3671628603c78bbd2c7e96',X'01a2d609edf473a1a418c156204c4aff','在南京租房两个月押一付三正常吗','转租的说先收三个月再退我一个月。我实习总共才七周，想问问大家短租都去哪看的','PUBLISHED',0,@seed_time - INTERVAL 922 MINUTE,@seed_time - INTERVAL 922 MINUTE),
  (X'01a2d609ef377630aa30b659eafb5fda',X'01a2d609edd47098aad9111a56a9dbcf','清书 6元一本 两本10元','长日将尽、献给阿尔吉侬的花束、夜晚的潜水艇。第一本书脊晒褪色了。要走了不想寄回家','PUBLISHED',0,@seed_time - INTERVAL 1333 MINUTE,@seed_time - INTERVAL 1333 MINUTE),
  (X'01a2d609ef387713830105e505127330',X'01a2d609edf670b0a1d3d88cfbae1303','奖学金到了。把去年跟我姐借的两千还给她了','她收了。过了五分钟给我发了个购物车截图，里面有我俩暑假试过没舍得买的两双鞋','PUBLISHED',0,@seed_time - INTERVAL 2870 MINUTE,@seed_time - INTERVAL 2870 MINUTE),
  (X'01a2d609ef397446b88eb17e497f5d57',X'01a2d609edda7784905a5fc48f0a0f1f','闭卷可以带一张A4，怎么决定写啥','目前字已经小到我得用手机拍照放大才能看了。准备重抄，想听听你们的取舍','PUBLISHED',0,@seed_time - INTERVAL 711 MINUTE,@seed_time - INTERVAL 711 MINUTE),
  (X'01a2d609ef3a7661b89c6ac8adf08879',X'01a2d609edf5740b8c1f54501073fcfd','19号在仙林借我尺子的女生','最后一场出来没看到你，我先带回来了。十五厘米，背后有两个字母，看到敲我','PUBLISHED',0,@seed_time - INTERVAL 2104 MINUTE,@seed_time - INTERVAL 2104 MINUTE),
  (X'01a2d609ef3b718d9d781d945babf769',X'01a2d609edf17634a70e0189c7d72b6c','南京到合肥有带猫一起拼车的吗','一月上旬。猫在家比较乖，出门怕生，我自己带航空箱。有人也准备带猫回家吗','PUBLISHED',0,@seed_time - INTERVAL 1480 MINUTE,@seed_time - INTERVAL 1480 MINUTE),
  (X'01a2d609ef3c76038fddc4a1873cd0d2',X'01a2d609eddc728083fdc9a8a55948b4','GPT 给我的 DOI 打开是一篇研究玉米的','我问的是视频表征学习。标题、卷期、作者看着都挺像那么回事，点开看到玉米田那刻真的很清醒','PUBLISHED',0,@seed_time - INTERVAL 209 MINUTE,@seed_time - INTERVAL 209 MINUTE),
  (X'01a2d609ef3d76daa6f354d940f4a240',X'01a2d609edcd72a3bdfa8bde4bbb63fa','下学期看课表和选课的时间','本科课表1月8号下午五点出，11号上午十点开始选。原通知在这，往下翻到选课那一段。
https://jw.nju.edu.cn/00/2d/c26263a852013/page.htm','PUBLISHED',0,@seed_time - INTERVAL 141 MINUTE,@seed_time - INTERVAL 141 MINUTE),
  (X'01a2d609ef3e733ba0befc48c41e3eef',X'01a2d609ede07077b1faed0636794008','评图前夜的打印店到底几点关门','如果凌晨三点发文件，早上八点拿是不是有点太看得起自己的排版速度','PUBLISHED',0,@seed_time - INTERVAL 2367 MINUTE,@seed_time - INTERVAL 2367 MINUTE),
  (X'01a2d609ef4073cd9dde2c58c0d55289',X'01a2d609ede372e6ac944653ff12f19e','寒假留校能不能把鱼缸也搬过去','可能要集中住宿，缸里有几条燕鱼和水草。之前留过校的同学是整缸搬还是找人接手了呀','PUBLISHED',0,@seed_time - INTERVAL 187 MINUTE,@seed_time - INTERVAL 187 MINUTE),
  (X'01a2d609ef4177c58e971cf4e01f49ec',X'01a2d609edd775b38f1747b47a948533','【已拼到】仙林拼3mm透明亚克力','准备切个小车底盘，板子300×150，我用掉左上角这一块。剩下的有人一起吗，今晚发dxf给我','PUBLISHED',1,@seed_time - INTERVAL 4598 MINUTE,@seed_time - INTERVAL 4598 MINUTE),
  (X'01a2d609ef4273baba405492900ef6b2',X'01a2d609ede2775fb28c6330238e32be','访谈转写把我们学校全写成了男大','我用替换全部改完以后又把“那名男大学生”改成了“那名南大学生”。老师刚问我怎么知道人家是哪个学校的','PUBLISHED',0,@seed_time - INTERVAL 807 MINUTE,@seed_time - INTERVAL 807 MINUTE),
  (X'01a2d609ef4371aa80e55740d2533669',X'01a2d609ede7775a809cbb9ad71a9956','今年考英语一的时候突然很想上高中','那时候一交卷就有人冲过来问我选的啥，那天出了考场我都不知道跟谁说','PUBLISHED',0,@seed_time - INTERVAL 3130 MINUTE,@seed_time - INTERVAL 3130 MINUTE),
  (X'01a2d609ef4477cd99daae4da4231c5b',X'01a2d609edeb70b1b5e5a682e61e16bd','浦口出有线耳机 15','出图里下面那副有线的，上面那对不出。排练室可以试','PUBLISHED',0,@seed_time - INTERVAL 3318 MINUTE,@seed_time - INTERVAL 3318 MINUTE),
  (X'01a2d609ef45715b93a0fc26cb89abd7',X'01a2d609edde715a9a8ade6de8934529','羊山湖这两天还有鸳鸯吗','想带家里小朋友去找这种公的，图是网上找的给他认鸟用的。最近见过的能不能说下在哪边','PUBLISHED',0,@seed_time - INTERVAL 568 MINUTE,@seed_time - INTERVAL 568 MINUTE),
  (X'01a2d609ef46756b8c82fc9b10ed549c',X'01a2d609edf875259dce5b1329ccd116','今年过得最快的一天','下午五点考完出来，发现妈妈从家里带了保温桶。她说上车前又热了一遍。到南京还烫。','PUBLISHED',0,@seed_time - INTERVAL 1740 MINUTE,@seed_time - INTERVAL 1740 MINUTE);

INSERT INTO post_tags(post_id,tag,slot) VALUES
  (X'01a2d609eedf74c4bfaed947a90a764d','仙林',0),
  (X'01a2d609eedf74c4bfaed947a90a764d','自习',1),
  (X'01a2d609eee076b4846fcdb152c6514d','闲置转让',0),
  (X'01a2d609eee076b4846fcdb152c6514d','仙林',1),
  (X'01a2d609eee1741bbc1d84319631e0d9','期末周',0),
  (X'01a2d609eee1741bbc1d84319631e0d9','树洞',1),
  (X'01a2d609eee273af9bfd29869c9564b2','志愿者',0),
  (X'01a2d609eee37516b039198805fb5921','考研',0),
  (X'01a2d609eee37516b039198805fb5921','树洞',1),
  (X'01a2d609eee4765898992cdda13edcfb','期末周',0),
  (X'01a2d609eee4765898992cdda13edcfb','热学',1),
  (X'01a2d609eee67613849a158bc91e7b6d','期末周',0),
  (X'01a2d609eee67613849a158bc91e7b6d','AI',1),
  (X'01a2d609eee77178b2b138c5dbccf8af','四六级',0),
  (X'01a2d609eee872f39f8b7d1d1d544cbf','苏州',0),
  (X'01a2d609eee872f39f8b7d1d1d544cbf','AI',1),
  (X'01a2d609eee97050baa4c07f9b671343','求职',0),
  (X'01a2d609eee97050baa4c07f9b671343','实习',1),
  (X'01a2d609eeea7284a2017b2ca8ff8d80','仙林',0),
  (X'01a2d609eeea7284a2017b2ca8ff8d80','期末周',1),
  (X'01a2d609eeeb708a9b20f22e9e400972','AI',0),
  (X'01a2d609eeec72ab8d5baa2113b80ce6','浦口',0),
  (X'01a2d609eeec72ab8d5baa2113b80ce6','干饭',1),
  (X'01a2d609eeed703c80d95cc7c9f4fdce','考研',0),
  (X'01a2d609eeed703c80d95cc7c9f4fdce','闲置转让',1),
  (X'01a2d609eeee76549b777f7af3fbec6a','课设',0),
  (X'01a2d609eeee76549b777f7af3fbec6a','AI',1),
  (X'01a2d609eef07755ab6ae0958803d5a6','跨年',0),
  (X'01a2d609eef07755ab6ae0958803d5a6','鼓楼',1),
  (X'01a2d609eef1752c92cdc7307513532c','仙林',0),
  (X'01a2d609eef1752c92cdc7307513532c','考研',1),
  (X'01a2d609eef1752c92cdc7307513532c','闲置转让',2),
  (X'01a2d609eef270bdb52b92441c07d42d','期末周',0),
  (X'01a2d609eef270bdb52b92441c07d42d','选课',1),
  (X'01a2d609eef3715394aed2c6071c5356','期末周',0),
  (X'01a2d609eef474ab8a2c131445007e58','闲置转让',0),
  (X'01a2d609eef474ab8a2c131445007e58','仙林',1),
  (X'01a2d609eef57663843eb037a51e11e1','游戏',0),
  (X'01a2d609eef672a5be25dd8278a02423','评教',0),
  (X'01a2d609eef672a5be25dd8278a02423','期末周',1),
  (X'01a2d609eef770e4851b4d473f72db74','AI',0),
  (X'01a2d609eef770e4851b4d473f72db74','树洞',1),
  (X'01a2d609eef97206b63bf242d0ff182a','课设',0),
  (X'01a2d609eef97206b63bf242d0ff182a','AI',1),
  (X'01a2d609eefa73b094bd124d0cd512aa','浦口',0),
  (X'01a2d609eefa73b094bd124d0cd512aa','音乐',1),
  (X'01a2d609eefb75ef99cbb698a31ee51e','电影',0),
  (X'01a2d609eefb75ef99cbb698a31ee51e','鼓楼',1),
  (X'01a2d609eefc70739e35c242b44145f1','仙林',0),
  (X'01a2d609eefc70739e35c242b44145f1','考研',1),
  (X'01a2d609eefe73428b2535f10678cbd2','求职',0),
  (X'01a2d609eefe73428b2535f10678cbd2','期末周',1),
  (X'01a2d609eeff75d2997188d603b63c32','求职',0),
  (X'01a2d609eeff75d2997188d603b63c32','考研',1),
  (X'01a2d609ef0070dcb7bf7c08f316d58c','期末周',0),
  (X'01a2d609ef0070dcb7bf7c08f316d58c','鼓楼',1),
  (X'01a2d609ef0171a4a1e3183543945b20','AI',0),
  (X'01a2d609ef0171a4a1e3183543945b20','论文',1),
  (X'01a2d609ef027542b31e9f57188fb532','期末周',0),
  (X'01a2d609ef0474ff87cdea471387dd95','闲置转让',0),
  (X'01a2d609ef0474ff87cdea471387dd95','四六级',1),
  (X'01a2d609ef05739fbce521a2aedde80f','仙林',0),
  (X'01a2d609ef05739fbce521a2aedde80f','闲置转让',1),
  (X'01a2d609ef0677c7897b253fa5204341','摄影',0),
  (X'01a2d609ef07763094f08c467d27f04f','选课',0),
  (X'01a2d609ef07763094f08c467d27f04f','树洞',1),
  (X'01a2d609ef0877c89391b1d74a02c5d7','跨年',0),
  (X'01a2d609ef097492932bfd6ab9ade53b','AI',0),
  (X'01a2d609ef097492932bfd6ab9ade53b','科研',1),
  (X'01a2d609ef0a735f97fa4a013c2faa86','仙林',0),
  (X'01a2d609ef0a735f97fa4a013c2faa86','搭子',1),
  (X'01a2d609ef0b74f4b7f2c27583d7ea40','期末周',0),
  (X'01a2d609ef0c72509b37ac5f638d7707','苏州',0),
  (X'01a2d609ef0c72509b37ac5f638d7707','拼车',1),
  (X'01a2d609ef0d750d804b08b68b9b5359','四六级',0),
  (X'01a2d609ef0f75a0bb0cec441a270200','实习',0),
  (X'01a2d609ef107677bbe0ec7184b927dc','仙林',0),
  (X'01a2d609ef107677bbe0ec7184b927dc','猫猫',1),
  (X'01a2d609ef1173bfb0e9e89d4abd675a','浦口',0),
  (X'01a2d609ef1173bfb0e9e89d4abd675a','干饭',1),
  (X'01a2d609ef12718e921592926d5f0f70','篮球',0),
  (X'01a2d609ef12718e921592926d5f0f70','摄影',1),
  (X'01a2d609ef1376dda5f366c911781bf7','摄影',0),
  (X'01a2d609ef1376dda5f366c911781bf7','壁纸',1),
  (X'01a2d609ef1476c388a5d6679d209a53','闲置转让',0),
  (X'01a2d609ef1476c388a5d6679d209a53','教材',1),
  (X'01a2d609ef1573a39a24dffbdbb6bdad','读书',0),
  (X'01a2d609ef1670229d68754db1a99a6f','闲置转让',0),
  (X'01a2d609ef18715b8fcc392ea09b994d','音乐',0),
  (X'01a2d609ef18715b8fcc392ea09b994d','浦口',1),
  (X'01a2d609ef1971658fe40e7236b941e0','音乐',0),
  (X'01a2d609ef1971658fe40e7236b941e0','课设',1),
  (X'01a2d609ef1a72ebb1a99b0723214ddd','宿舍',0),
  (X'01a2d609ef1a72ebb1a99b0723214ddd','电脑',1),
  (X'01a2d609ef1b72cf967d255538615a2c','音乐',0),
  (X'01a2d609ef1b72cf967d255538615a2c','跨年',1),
  (X'01a2d609ef1c73799937b0159167a710','课设',0),
  (X'01a2d609ef1c73799937b0159167a710','AI',1),
  (X'01a2d609ef1d734ba35aa75286ecd769','苏州',0),
  (X'01a2d609ef1d734ba35aa75286ecd769','闲置转让',1),
  (X'01a2d609ef1e730d93e5836b4a13231a','网球',0),
  (X'01a2d609ef1e730d93e5836b4a13231a','仙林',1),
  (X'01a2d609ef1f7619a7155349755154e7','考研',0),
  (X'01a2d609ef1f7619a7155349755154e7','闲置转让',1),
  (X'01a2d609ef21766b88e115288a50dc12','鼓楼',0),
  (X'01a2d609ef21766b88e115288a50dc12','鲜花',1),
  (X'01a2d609ef227751b54987d3eba162cd','寒假',0),
  (X'01a2d609ef227751b54987d3eba162cd','旅行',1),
  (X'01a2d609ef2376fbb56f0aca6ea2ac0e','论文',0),
  (X'01a2d609ef2472db87e4d55fed5c95e7','键盘',0),
  (X'01a2d609ef25714b843034cd8d252972','毕设',0),
  (X'01a2d609ef25714b843034cd8d252972','访谈',1),
  (X'01a2d609ef267683b76e03171022fe40','苏州',0),
  (X'01a2d609ef267683b76e03171022fe40','音乐跑',1),
  (X'01a2d609ef2774a2943d8af03223acef','游戏',0),
  (X'01a2d609ef2875849c2f55364fe6a024','求职',0),
  (X'01a2d609ef29718689f00fc58ad49387','运动',0),
  (X'01a2d609ef2b72ed8d0fe42d77635868','选课',0),
  (X'01a2d609ef2c7145b63d3e8237593462','足球',0),
  (X'01a2d609ef2d74c6818c57763826834a','鼓楼',0),
  (X'01a2d609ef2e71dfa59bf85d57f279a7','摄影',0),
  (X'01a2d609ef2e71dfa59bf85d57f279a7','闲置转让',1),
  (X'01a2d609ef2f74f4b8f5fde196ee4662','AI',0),
  (X'01a2d609ef3071e693547def5e2d8d74','摄影',0),
  (X'01a2d609ef317519825df1280194baa8','文具',0),
  (X'01a2d609ef3271588ef79111c5131eaf','四六级',0),
  (X'01a2d609ef3377c8a57501835ff04ae7','音乐',0),
  (X'01a2d609ef3377c8a57501835ff04ae7','树洞',1),
  (X'01a2d609ef3570a6882f3e2c65057008','电子',0),
  (X'01a2d609ef3570a6882f3e2c65057008','仙林',1),
  (X'01a2d609ef3671628603c78bbd2c7e96','求职',0),
  (X'01a2d609ef3671628603c78bbd2c7e96','寒假',1),
  (X'01a2d609ef377630aa30b659eafb5fda','闲置转让',0),
  (X'01a2d609ef377630aa30b659eafb5fda','仙林',1),
  (X'01a2d609ef387713830105e505127330','树洞',0),
  (X'01a2d609ef397446b88eb17e497f5d57','期末周',0),
  (X'01a2d609ef3a7661b89c6ac8adf08879','失物招领',0),
  (X'01a2d609ef3a7661b89c6ac8adf08879','考研',1),
  (X'01a2d609ef3b718d9d781d945babf769','寒假',0),
  (X'01a2d609ef3b718d9d781d945babf769','拼车',1),
  (X'01a2d609ef3c76038fddc4a1873cd0d2','AI',0),
  (X'01a2d609ef3c76038fddc4a1873cd0d2','科研',1),
  (X'01a2d609ef3d76daa6f354d940f4a240','选课',0),
  (X'01a2d609ef3e733ba0befc48c41e3eef','鼓楼',0),
  (X'01a2d609ef3e733ba0befc48c41e3eef','课设',1),
  (X'01a2d609ef4073cd9dde2c58c0d55289','寒假',0),
  (X'01a2d609ef4073cd9dde2c58c0d55289','实习',1),
  (X'01a2d609ef4177c58e971cf4e01f49ec','课设',0),
  (X'01a2d609ef4273baba405492900ef6b2','毕设',0),
  (X'01a2d609ef4273baba405492900ef6b2','AI',1),
  (X'01a2d609ef4477cd99daae4da4231c5b','浦口',0),
  (X'01a2d609ef4477cd99daae4da4231c5b','闲置转让',1),
  (X'01a2d609ef45715b93a0fc26cb89abd7','仙林',0),
  (X'01a2d609ef45715b93a0fc26cb89abd7','观鸟',1),
  (X'01a2d609ef46756b8c82fc9b10ed549c','树洞',0);

INSERT INTO post_files(post_id,file_id,sort_order) VALUES
  (X'01a2d609eedf74c4bfaed947a90a764d',X'01a2d609ee1d7699a99f7271e9d850b5',0),
  (X'01a2d609ef107677bbe0ec7184b927dc',X'01a2d609ee407580bdf3de0a4365c715',0),
  (X'01a2d609ef1173bfb0e9e89d4abd675a',X'01a2d609ee4175e8ad4d0a7131288d95',0),
  (X'01a2d609ef12718e921592926d5f0f70',X'01a2d609ee427669adbbe7af6acb0a01',0),
  (X'01a2d609ef12718e921592926d5f0f70',X'01a2d609ee4372f1b4daaf5c22a57416',1),
  (X'01a2d609ef1376dda5f366c911781bf7',X'01a2d609ee44755ead258b5f74f6aa80',0),
  (X'01a2d609ef1376dda5f366c911781bf7',X'01a2d609ee4570f48a7e03a1a011cf1d',1),
  (X'01a2d609ef1376dda5f366c911781bf7',X'01a2d609ee4677dc868cf135c7aaad30',2),
  (X'01a2d609ef1573a39a24dffbdbb6bdad',X'01a2d609ee48759fbb25190b7d0ecff4',0),
  (X'01a2d609ef1573a39a24dffbdbb6bdad',X'01a2d609ee4973429b44442f0a8314e1',1),
  (X'01a2d609ef1573a39a24dffbdbb6bdad',X'01a2d609ee4a74dfbf67f3c26f39fb2c',2),
  (X'01a2d609ef1573a39a24dffbdbb6bdad',X'01a2d609ee4b733daaad919eaf6def2a',3),
  (X'01a2d609ef18715b8fcc392ea09b994d',X'01a2d609ee4c7773a5f92bc0b39509b9',0),
  (X'01a2d609ef1a72ebb1a99b0723214ddd',X'01a2d609ee4d77c4a2e3c4507a054104',0),
  (X'01a2d609ef1b72cf967d255538615a2c',X'01a2d609ee4e73cb89a2971651c90a3f',0),
  (X'01a2d609ef1e730d93e5836b4a13231a',X'01a2d609ee4f7243a5b0386f79d3a55f',0),
  (X'01a2d609ef21766b88e115288a50dc12',X'01a2d609ee50718c9b7bf87f3365800e',0),
  (X'01a2d609ef21766b88e115288a50dc12',X'01a2d609ee517508b4a2379f4f8555d2',1),
  (X'01a2d609ef227751b54987d3eba162cd',X'01a2d609ee5371a2af872d79896f0c33',0),
  (X'01a2d609ef227751b54987d3eba162cd',X'01a2d609ee54733ea61cb63add1809ce',1),
  (X'01a2d609ef227751b54987d3eba162cd',X'01a2d609ee5574debf511a148960b7ee',2),
  (X'01a2d609ef2c7145b63d3e8237593462',X'01a2d609ee5672aaaf3418b30928be43',0),
  (X'01a2d609ef3071e693547def5e2d8d74',X'01a2d609ee5775bebcbbe28d55da5941',0),
  (X'01a2d609ef317519825df1280194baa8',X'01a2d609ee58773ea2a3e82c28bfa130',0);
UPDATE files f JOIN post_files pf ON pf.file_id=f.id JOIN posts p ON p.id=pf.post_id SET f.created_at=p.created_at;

INSERT INTO posts(id,author_id,title,content,status,comments_closed,created_at,updated_at) VALUES
  (X'01a2d609ef47739b84a81d2d1cd2a302',X'01a2d609ede9701b9b59c44370d19158','仙林收羽毛球拍 50以内','上课用，线没断就行，不收一对的。顺便问下第一节课要自带拍子吗','PUBLISHED',0,@seed_time - INTERVAL 530 MINUTE,@seed_time - INTERVAL 530 MINUTE),
  (X'01a2d609ef4974a099f4ca5456c5e0c9',X'01a2d609eddc728083fdc9a8a55948b4','表征王的代码开了','https://github.com/zju3dv/SADL
下周组会轮到我。刚往前补到 I-JEPA，有没有也从头看的，想对下笔记。
配图是 I-JEPA 原论文第 3 页图 3 https://arxiv.org/pdf/2301.08243#page=3','PUBLISHED',0,@seed_time - INTERVAL 183 MINUTE,@seed_time - INTERVAL 183 MINUTE),
  (X'01a2d609ef4a714397e646d7bd10c8f1',X'01a2d609edef74eebf5c21c15f13b228','杜厦一楼捡到一只左耳机','杜厦一楼靠门，把自己那只放回盒子才发现桌上还有一只白的。已交服务台，别来座位找我啦','PUBLISHED',0,@seed_time - INTERVAL 406 MINUTE,@seed_time - INTERVAL 406 MINUTE),
  (X'01a2d609ef4b7288a45f592e917938de',X'01a2d609edcd72a3bdfa8bde4bbb63fa','南园出24寸显示器 180可刀','1080p 75Hz，HDMI线和电源都在。右下有个亮点，白底看不出，黑底明显。盒子没了，南园自提。找了张差不多的桌搭给大家看下大小，亮点拍不出来，带电脑来试吧','PUBLISHED',0,@seed_time - INTERVAL 63 MINUTE,@seed_time - INTERVAL 63 MINUTE),
  (X'01a2d609ef4c755ea00f6190a8bb471a',X'01a2d609ede172f2b802a75a384c9b3d','本质哥那个群到底多少人啊','我已经在三个完全不相关的群看到有人说他也在群里了','PUBLISHED',0,@seed_time - INTERVAL 340 MINUTE,@seed_time - INTERVAL 340 MINUTE),
  (X'01a2d609ef4d764f9f2e61cae3440fc0',X'01a2d609ede2775fb28c6330238e32be','期末复习记录 防止我又睡过去','今天打算重做前五章作业，先把进度发一下

更：还在第二章，之前跟着答案写没觉得题有这么多。。。','PUBLISHED',0,@seed_time - INTERVAL 841 MINUTE,@seed_time - INTERVAL 180 MINUTE),
  (X'01a2d609ef4e73fb9e213e6ddd694149',X'01a2d609edec74b9bb90068f7afd5af8','苏州去北站，早上六点缺一','周六，校门口上车。现在三个人两个箱子，再来个只带包的吧','PUBLISHED',0,@seed_time - INTERVAL 141 MINUTE,@seed_time - INTERVAL 141 MINUTE),
  (X'01a2d609ef4f75a980d4f78fef899445',X'01a2d609edd07742bfba8857867d0ebc','求汉口路一个人吃的馆子','夜班出来不想吃面了，二十左右，最好能点半份菜','PUBLISHED',0,@seed_time - INTERVAL 159 MINUTE,@seed_time - INTERVAL 159 MINUTE),
  (X'01a2d609ef50711f9f76a1524929d1e9',X'01a2d609edd37214b8d062bfb14b5198','仙林收辆通勤车 150以内','想找图里这种低跨的，有车筐最好。座管能调，刹车得灵。新旧无所谓，能先试骑一圈吗','PUBLISHED',0,@seed_time - INTERVAL 201 MINUTE,@seed_time - INTERVAL 201 MINUTE),
  (X'01a2d609ef52721997ce7ff36e50227a',X'01a2d609ede7775a809cbb9ad71a9956','体育课的定向越野到底在干啥','路痴，第一次来仙林找宿舍绕了四十分钟。这个是不是不太适合我','PUBLISHED',0,@seed_time - INTERVAL 214 MINUTE,@seed_time - INTERVAL 214 MINUTE),
  (X'01a2d609ef5370ce88aa7e11ba670b17',X'01a2d609edcb772e9ce66bd8403ac105','收个20寸登机箱，轮子好推就行','20寸，预算80。我的箱子刚在二源广场掉了一个轮，剩下三个也快不行了。最好能让我装两本书拖一圈试试','PUBLISHED',0,@seed_time - INTERVAL 324 MINUTE,@seed_time - INTERVAL 324 MINUTE),
  (X'01a2d609ef5477479c6a37bd16c02cf8',X'01a2d609edd27035bd0f9cedfe8713da','捞昨晚敬文门口弹琴的女生','你走了之后有个小朋友拿树枝当话筒，把你没唱完的最后一句唱完了。特别可爱，想让你知道一下','PUBLISHED',0,@seed_time - INTERVAL 356 MINUTE,@seed_time - INTERVAL 356 MINUTE),
  (X'01a2d609ef5575329203500a636c10a7',X'01a2d609edee72fe9b4d9564a7f6437b','苏州借一下2.5的内六角','图里这种L形的。宿舍那把3的塞不进去，2的直打滑。借五分钟自己来拿','PUBLISHED',0,@seed_time - INTERVAL 93 MINUTE,@seed_time - INTERVAL 93 MINUTE),
  (X'01a2d609ef567685991bfe037dbf74ef',X'01a2d609edea75ea99bd3cbe86dec8e0','收到第一封拒信了','居然还有点高兴，投出去二十几份终于有人理我了','PUBLISHED',0,@seed_time - INTERVAL 430 MINUTE,@seed_time - INTERVAL 430 MINUTE),
  (X'01a2d609ef57704a8aa80c7791e665a5',X'01a2d609edeb70b1b5e5a682e61e16bd','跨年缺一个键盘手','浦口，排《普通朋友》，降全音。鼓贝斯吉他主唱都齐了。周三晚上和周六下午各排一次，现场有琴。能来的私我','PUBLISHED',0,@seed_time - INTERVAL 472 MINUTE,@seed_time - INTERVAL 472 MINUTE),
  (X'01a2d609ef587584b7781fb635584b09',X'01a2d609edda7784905a5fc48f0a0f1f','已找回！化学楼到四组团丢了一只手套','灰色右手，拇指补过，姥姥织的。
更：挂在车把手上了，谢谢路过的好心人！！','PUBLISHED',1,@seed_time - INTERVAL 513 MINUTE,@seed_time - INTERVAL 513 MINUTE),
  (X'01a2d609ef597724a032ae5df314c3b3',X'01a2d609eddf7751813326b68f2ea113','很久没觉得食堂这么好吃了','下午答完辩，打开手机全是问结果的。排到我了阿姨也问我，问我要不要浇点汤','PUBLISHED',0,@seed_time - INTERVAL 578 MINUTE,@seed_time - INTERVAL 578 MINUTE),
  (X'01a2d609ef5a750485370b0c1b5953cd',X'01a2d609edcc71aeb9ad416de5ad5f67','送一根C转DP，另出笔记本支架','线1米5，我这边能上2k144。支架是图里这种铝合金的，边上掉了个胶垫，15块','PUBLISHED',0,@seed_time - INTERVAL 620 MINUTE,@seed_time - INTERVAL 620 MINUTE),
  (X'01a2d609ef5c75f8b5cd94cb108e3b30',X'01a2d609ede07077b1faed0636794008','收手推车/借也行','准备收个24寸显示器，量了下比我想象的大好多，谁能借个车从南园拖到建筑馆？会还的！','PUBLISHED',0,@seed_time - INTERVAL 817 MINUTE,@seed_time - INTERVAL 817 MINUTE),
  (X'01a2d609ef5d710d9d2f66ed500c9e69',X'01a2d609edd673e8a202672e6bb973e3','周末修车摊招个人帮忙签到','到场的师傅和志愿者自己签，帮忙看一下领工具有没有漏填。中午包饭','PENDING_REVIEW',0,@seed_time - INTERVAL 905 MINUTE,@seed_time - INTERVAL 905 MINUTE),
  (X'01a2d609ef5e76ec811b954afc55d525',X'01a2d609edf473a1a418c156204c4aff','这俩橘白是一只吗','杜厦周围还有几只啊，翻相册越看越不像同一只','PUBLISHED',0,@seed_time - INTERVAL 9 MINUTE,@seed_time - INTERVAL 9 MINUTE),
  (X'01a2d609ef5f75cda0b45b02812ffd1c',X'01a2d609edd577429fc65b0d484354fd','周五南站拼车 还差一个','早上六点二十南园门口，赶八点前的车。司机说大箱子最多放两个，目前还有一个位置','PUBLISHED',0,@seed_time - INTERVAL 268 MINUTE,@seed_time - INTERVAL 268 MINUTE),
  (X'01a2d609ef60716a818cebf21334a1c6',X'01a2d609eddc728083fdc9a8a55948b4','为什么训练集准确率比验证集还低','第一轮差了十五个点，跑到第十一轮还差五个。切分是按文件名分的，刚查过没重复，下面是两条曲线','PUBLISHED',0,@seed_time - INTERVAL 1247 MINUTE,@seed_time - INTERVAL 1247 MINUTE),
  (X'01a2d609ef6177659b0a48ac929db900',X'01a2d609edf670b0a1d3d88cfbae1303','在地铁里听见我妈的声音','差点条件反射喊了一声妈。是后排阿姨跟我一个县的，连说“马上就到家”的调子都一样。想买票了','PUBLISHED',0,@seed_time - INTERVAL 1385 MINUTE,@seed_time - INTERVAL 1385 MINUTE),
  (X'01a2d609ef62709695e282425c3beb5a',X'01a2d609edcf755993a4f174eb820003','【已出】仙林转椅80','黑色带轮子的那把，坐垫边缘有点磨。没电梯，最好找个人一起抬。
更：搬走了','PUBLISHED',1,@seed_time - INTERVAL 1496 MINUTE,@seed_time - INTERVAL 1496 MINUTE),
  (X'01a2d609ef637027b44b75ab5847418a',X'01a2d609ede372e6ac944653ff12f19e','山姆麻薯有人分吗','想吃两个，但上次一个人吃完一盒之后有半年没碰过了','PUBLISHED',0,@seed_time - INTERVAL 1590 MINUTE,@seed_time - INTERVAL 1590 MINUTE),
  (X'01a2d609ef6571e1bd887b239702fde9',X'01a2d609ede87490993ae3633227b7a7','有没有人跟我一样退了课还在上','前几周没舍得退，上周终于退了。今天早八走到教室门口才想起来','PUBLISHED',0,@seed_time - INTERVAL 1680 MINUTE,@seed_time - INTERVAL 1680 MINUTE),
  (X'01a2d609ef6674c5afa1b2e49ad42a31',X'01a2d609edd876888ebb8fe101ee7786','南园丢了台黑色相机','最后一次用是在水房附近。黑机身配红黑肩带，和图里差不多。肩带断过缝了一截，机身编号可以核对。捡到麻烦私信我一下','PUBLISHED',0,@seed_time - INTERVAL 1770 MINUTE,@seed_time - INTERVAL 1770 MINUTE),
  (X'01a2d609ef677690a73b98bc0ab08491',X'01a2d609edf875259dce5b1329ccd116','方肇周 羽毛球双打 3等1','周日下午两点到四点，场地已订，球费平摊。新手局，能发过网就来','PUBLISHED',0,@seed_time - INTERVAL 2030 MINUTE,@seed_time - INTERVAL 2030 MINUTE),
  (X'01a2d609ef687145abfd55ded666d18d',X'01a2d609edd9772b90eadd8dfd74d9fb','概率论能带函数计算器吗','手头有台 fx-991CN X，老师只说不能编程。上过的同学考试让用这款吗','PUBLISHED',0,@seed_time - INTERVAL 2319 MINUTE,@seed_time - INTERVAL 2319 MINUTE),
  (X'01a2d609ef697259bb8efd801faa4ce6',X'01a2d609edec74b9bb90068f7afd5af8','收个二手小米手环','跑步用 8或者9都行，屏幕花无所谓，能撑三天就好。最好有充电线','PUBLISHED',0,@seed_time - INTERVAL 2488 MINUTE,@seed_time - INTERVAL 2488 MINUTE),
  (X'01a2d609ef6a75468522f5ba9c94bde6',X'01a2d609edd47098aad9111a56a9dbcf','收二手《数据库系统概念》第七版','中译本，紫色封面那本，别的版不用了。可以拿离散数学跟你换','PUBLISHED',0,@seed_time - INTERVAL 2858 MINUTE,@seed_time - INTERVAL 2858 MINUTE),
  (X'01a2d609ef6b7695bb360648ba2726db',X'01a2d609edcb772e9ce66bd8403ac105','数据库最后一节课说这两题考不考啊','发的习题里最后这两道，我记得老师说不展开了，室友说是让我们自己看。到底哪种啊','PUBLISHED',0,@seed_time - INTERVAL 3245 MINUTE,@seed_time - INTERVAL 3245 MINUTE),
  (X'01a2d609ef6c761a81a713eb317278d7',X'01a2d609ede57423bae1b63c8fef1fb5','面试让我介绍最熟悉的项目','脑子一片空白，差点开始讲自己怎么把5公里跑进25分','PUBLISHED',0,@seed_time - INTERVAL 3876 MINUTE,@seed_time - INTERVAL 3876 MINUTE),
  (X'01a2d609ef6e71439d9e1ce1f28b8f95',X'01a2d609edfa73ecb882137118107238','便宜印社刊，有社团要拼单吗','印厂说满两百本再便宜一块，差七十本。封面可以不一样，内页得一样厚','PUBLISHED',0,@seed_time - INTERVAL 4208 MINUTE,@seed_time - INTERVAL 4208 MINUTE),
  (X'01a2d609ef6f718dad3eeeff5dcdd956',X'01a2d609edd673e8a202672e6bb973e3','周末摆摊志愿者签到改到东边了','西连廊在搬东西，到了找穿绿马甲的同学登记，人齐就开摊','PUBLISHED',0,@seed_time - INTERVAL 4477 MINUTE,@seed_time - INTERVAL 4477 MINUTE),
  (X'01a2d609ef7075d1bc849aab8d463352',X'01a2d609ede87490993ae3633227b7a7','求帮忙讲座签到','有课去不了，帮我把名字签上就行','REJECTED',0,@seed_time - INTERVAL 4830 MINUTE,@seed_time - INTERVAL 4830 MINUTE),
  (X'01a2d609ef7170508559faba1f2b3bb2',X'01a2d609edfa73ecb882137118107238','社团物料团购每天开团','加急贴纸、挂绳、横幅都有，私聊发你报价表，每天都能拼','HIDDEN',0,@seed_time - INTERVAL 5231 MINUTE,@seed_time - INTERVAL 5231 MINUTE),
  (X'01a2d609ef72727a84b3a954541e45d6',X'01a2d609eded710888559b5ce85556d8','摄影课找人互拍 已约到','下午有空的来，想试试逆光。已约到同学，删啦','DELETED',0,@seed_time - INTERVAL 5740 MINUTE,@seed_time - INTERVAL 5740 MINUTE),
  (X'01a2d609ef7375d6832a8a7d054ed8b3',X'01a2d609edce714ba7ed95b0ef8a8f91','找两位同学试镜头，不收费','想拍一组赶早八的照片，背书包跑就行，不用真迟到。周三早上在二源广场，拍完原图给你','PUBLISHED',0,@seed_time - INTERVAL 6387 MINUTE,@seed_time - INTERVAL 6387 MINUTE),
  (X'01a2d609ef7474529c64fa3e30cb06a6',X'01a2d609edcc71aeb9ad416de5ad5f67','【已出】闲置固态一块','换下来的三星盘，95，当面测完再拿走，仙林自取','PUBLISHED',1,@seed_time - INTERVAL 7035 MINUTE,@seed_time - INTERVAL 7035 MINUTE),
  (X'01a2d609ef7574699655ed05f548a544',X'01a2d609edd37214b8d062bfb14b5198','有人出二手搬家小拖车吗','上次搬椅子欠室友两顿饭，寒假再搬他应该不会理我了','PUBLISHED',0,@seed_time - INTERVAL 8562 MINUTE,@seed_time - INTERVAL 8562 MINUTE),
  (X'01a2d609ef76762e8393dd839ac35998',X'01a2d609edeb70b1b5e5a682e61e16bd','浦口有没有人拿错变调夹','我的是红色的，跟图里这款一样。现在琴包里多了个银的，周末来排练的同学麻烦看下','PUBLISHED',0,@seed_time - INTERVAL 10295 MINUTE,@seed_time - INTERVAL 10295 MINUTE);

INSERT INTO post_tags(post_id,tag,slot) VALUES
  (X'01a2d609ef47739b84a81d2d1cd2a302','仙林',0),
  (X'01a2d609ef47739b84a81d2d1cd2a302','闲置转让',1),
  (X'01a2d609ef47739b84a81d2d1cd2a302','羽毛球',2),
  (X'01a2d609ef4974a099f4ca5456c5e0c9','JEPA',0),
  (X'01a2d609ef4974a099f4ca5456c5e0c9','科研',1),
  (X'01a2d609ef4974a099f4ca5456c5e0c9','表征王',2),
  (X'01a2d609ef4a714397e646d7bd10c8f1','失物招领',0),
  (X'01a2d609ef4a714397e646d7bd10c8f1','仙林',1),
  (X'01a2d609ef4b7288a45f592e917938de','鼓楼',0),
  (X'01a2d609ef4b7288a45f592e917938de','闲置转让',1),
  (X'01a2d609ef4c755ea00f6190a8bb471a','具身智能',0),
  (X'01a2d609ef4c755ea00f6190a8bb471a','本质哥',1),
  (X'01a2d609ef4d764f9f2e61cae3440fc0','树洞',0),
  (X'01a2d609ef4d764f9f2e61cae3440fc0','期末周',1),
  (X'01a2d609ef4e73fb9e213e6ddd694149','苏州',0),
  (X'01a2d609ef4e73fb9e213e6ddd694149','拼车',1),
  (X'01a2d609ef4f75a980d4f78fef899445','鼓楼',0),
  (X'01a2d609ef4f75a980d4f78fef899445','今天吃什么',1),
  (X'01a2d609ef50711f9f76a1524929d1e9','仙林',0),
  (X'01a2d609ef50711f9f76a1524929d1e9','闲置转让',1),
  (X'01a2d609ef50711f9f76a1524929d1e9','骑行',2),
  (X'01a2d609ef52721997ce7ff36e50227a','选课',0),
  (X'01a2d609ef5370ce88aa7e11ba670b17','仙林',0),
  (X'01a2d609ef5370ce88aa7e11ba670b17','闲置转让',1),
  (X'01a2d609ef5477479c6a37bd16c02cf8','树洞',0),
  (X'01a2d609ef5575329203500a636c10a7','苏州',0),
  (X'01a2d609ef5575329203500a636c10a7','设备互助',1),
  (X'01a2d609ef567685991bfe037dbf74ef','树洞',0),
  (X'01a2d609ef567685991bfe037dbf74ef','实习',1),
  (X'01a2d609ef57704a8aa80c7791e665a5','浦口',0),
  (X'01a2d609ef57704a8aa80c7791e665a5','组队',1),
  (X'01a2d609ef57704a8aa80c7791e665a5','音乐',2),
  (X'01a2d609ef587584b7781fb635584b09','失物招领',0),
  (X'01a2d609ef587584b7781fb635584b09','仙林',1),
  (X'01a2d609ef597724a032ae5df314c3b3','树洞',0),
  (X'01a2d609ef5a750485370b0c1b5953cd','仙林',0),
  (X'01a2d609ef5a750485370b0c1b5953cd','闲置转让',1),
  (X'01a2d609ef5a750485370b0c1b5953cd','设备互助',2),
  (X'01a2d609ef5c75f8b5cd94cb108e3b30','鼓楼',0),
  (X'01a2d609ef5c75f8b5cd94cb108e3b30','闲置转让',1),
  (X'01a2d609ef5d710d9d2f66ed500c9e69','志愿服务',0),
  (X'01a2d609ef5d710d9d2f66ed500c9e69','仙林',1),
  (X'01a2d609ef5e76ec811b954afc55d525','猫',0),
  (X'01a2d609ef5e76ec811b954afc55d525','仙林',1),
  (X'01a2d609ef5f75cda0b45b02812ffd1c','鼓楼',0),
  (X'01a2d609ef5f75cda0b45b02812ffd1c','拼车',1),
  (X'01a2d609ef60716a818cebf21334a1c6','学习交流',0),
  (X'01a2d609ef6177659b0a48ac929db900','树洞',0),
  (X'01a2d609ef62709695e282425c3beb5a','闲置转让',0),
  (X'01a2d609ef62709695e282425c3beb5a','仙林',1),
  (X'01a2d609ef637027b44b75ab5847418a','鼓楼',0),
  (X'01a2d609ef637027b44b75ab5847418a','拼单',1),
  (X'01a2d609ef6571e1bd887b239702fde9','树洞',0),
  (X'01a2d609ef6571e1bd887b239702fde9','选课',1),
  (X'01a2d609ef6674c5afa1b2e49ad42a31','鼓楼',0),
  (X'01a2d609ef6674c5afa1b2e49ad42a31','失物招领',1),
  (X'01a2d609ef677690a73b98bc0ab08491','组队',0),
  (X'01a2d609ef677690a73b98bc0ab08491','仙林',1),
  (X'01a2d609ef687145abfd55ded666d18d','期末周',0),
  (X'01a2d609ef687145abfd55ded666d18d','学习交流',1),
  (X'01a2d609ef697259bb8efd801faa4ce6','苏州',0),
  (X'01a2d609ef697259bb8efd801faa4ce6','闲置转让',1),
  (X'01a2d609ef6a75468522f5ba9c94bde6','闲置转让',0),
  (X'01a2d609ef6a75468522f5ba9c94bde6','教材',1),
  (X'01a2d609ef6b7695bb360648ba2726db','树洞',0),
  (X'01a2d609ef6b7695bb360648ba2726db','期末周',1),
  (X'01a2d609ef6c761a81a713eb317278d7','树洞',0),
  (X'01a2d609ef6c761a81a713eb317278d7','实习',1),
  (X'01a2d609ef6e71439d9e1ce1f28b8f95','浦口',0),
  (X'01a2d609ef6e71439d9e1ce1f28b8f95','闲置转让',1),
  (X'01a2d609ef6f718dad3eeeff5dcdd956','志愿服务',0),
  (X'01a2d609ef7075d1bc849aab8d463352','求助',0),
  (X'01a2d609ef7170508559faba1f2b3bb2','闲置转让',0),
  (X'01a2d609ef72727a84b3a954541e45d6','浦口',0),
  (X'01a2d609ef72727a84b3a954541e45d6','组队',1),
  (X'01a2d609ef7375d6832a8a7d054ed8b3','摄影',0),
  (X'01a2d609ef7375d6832a8a7d054ed8b3','仙林',1),
  (X'01a2d609ef7474529c64fa3e30cb06a6','设备互助',0),
  (X'01a2d609ef7474529c64fa3e30cb06a6','仙林',1),
  (X'01a2d609ef7574699655ed05f548a544','闲置转让',0),
  (X'01a2d609ef7574699655ed05f548a544','仙林',1),
  (X'01a2d609ef76762e8393dd839ac35998','浦口',0),
  (X'01a2d609ef76762e8393dd839ac35998','音乐',1);

INSERT INTO posts(id,author_id,title,content,status,comments_closed,created_at,updated_at) VALUES
  (X'01a2d609ef7870af94a3ddc6d929582f',X'01a2d609edec74b9bb90068f7afd5af8','Skydive 对做具身的影响大吗','https://www.bilibili.com/video/BV1iJUTzWEhP/
看后面那段，延迟这么低的吗？我自己连学校内网远程操控都没这么顺','PUBLISHED',0,@seed_time - INTERVAL 7285 MINUTE,@seed_time - INTERVAL 7285 MINUTE),
  (X'01a2d609ef79712d8dfea657dfd3405a',X'01a2d609edde715a9a8ade6de8934529','Claude那270个生物学猜想有做这个方向的同学看过吗','翻到一条说蜂鸟可能没有杀伤性T细胞。我搜了一下中文出来的几乎全是这几天的ai新闻，之前有人提过吗？

目录在这 https://www.anthropic.com/conjectures','PUBLISHED',0,@seed_time - INTERVAL 874 MINUTE,@seed_time - INTERVAL 874 MINUTE),
  (X'01a2d609ef7a7195ae2f73ab246de33b',X'01a2d609edd9772b90eadd8dfd74d9fb','Claude 那批 Lean 证明求个题目列表','群里有发41的，有人说是59，还有人说56。想找个能看到具体命题的地方，有链接吗','PUBLISHED',0,@seed_time - INTERVAL 512 MINUTE,@seed_time - INTERVAL 512 MINUTE),
  (X'01a2d609ef7b70ecb14f9f43d3673e3b',X'01a2d609edee72fe9b4d9564a7f6437b','有人跑过 open_solved_jepa 吗','https://github.com/vanwayplus/open_solved_jepa
之前跟着这个第三方复现跑的，现在想换官方的。有没有两个都试过的，单卡大概要留多久？','PUBLISHED',0,@seed_time - INTERVAL 462 MINUTE,@seed_time - INTERVAL 462 MINUTE),
  (X'01a2d609ef7c72c2b51493e454d8b9bb',X'01a2d609edd07742bfba8857867d0ebc','有上周五那节选修的同学吗','你们那节课英文展示，提问的时候也要说英文吗？我们周三讲 Claude 那个鲨鱼嗅觉的猜想，怕到时候听不懂','PUBLISHED',0,@seed_time - INTERVAL 1540 MINUTE,@seed_time - INTERVAL 1540 MINUTE),
  (X'01a2d609ef7d778db635b546651820bf',X'01a2d609edf275dfb36a93820924b262','OpenAI数学题更新记录','https://github.com/openai/math/blob/main/history.md
存一下，之前一直以为这仓库就最开始那几篇','PUBLISHED',0,@seed_time - INTERVAL 156 MINUTE,@seed_time - INTERVAL 156 MINUTE),
  (X'01a2d609ef7e749c913a5ca0d47bae50',X'01a2d609eded710888559b5ce85556d8','求助 pr字幕能不能全部替换','已经切好轴了，导出来发现夹爪全部识别成假爪。。。几十处手动改好麻烦','PUBLISHED',0,@seed_time - INTERVAL 703 MINUTE,@seed_time - INTERVAL 703 MINUTE),
  (X'01a2d609ef7f739683909bb6698d0028',X'01a2d609edd577429fc65b0d484354fd','Zotero怎么引用github上的东西','法学的，之前没引过代码。想引用OpenAI这次放出来的数学文章，没有期刊页码，是当网页引吗','PUBLISHED',0,@seed_time - INTERVAL 367 MINUTE,@seed_time - INTERVAL 367 MINUTE),
  (X'01a2d609ef8070a9981736c0e35bcd76',X'01a2d609ede172f2b802a75a384c9b3d','电子楼附近哪里能借电烙铁','小车摔下去一根线掉了。平时去的那间实验室这周锁了，有没有别的地方能补焊？','PUBLISHED',0,@seed_time - INTERVAL 54 MINUTE,@seed_time - INTERVAL 54 MINUTE),
  (X'01a2d609ef817592a17e578fffccf2be',X'01a2d609edf473a1a418c156204c4aff','Claude生物学猜想那个钱本科生能申吗','有没有人看过申请要求，师兄刚把链接发群里了','PUBLISHED',0,@seed_time - INTERVAL 2013 MINUTE,@seed_time - INTERVAL 2013 MINUTE),
  (X'01a2d609ef8374ac9e548a3a605663af',X'01a2d609edd9772b90eadd8dfd74d9fb','陶哲轩博客上那篇海滩有人看了吗','https://terrytao.wordpress.com/2026/12/20/ai-and-the-infinite-beach-of-mathematics/
Adam Larios 写的客座文章。最近在纠结要不要继续读数学，想听听在读的学长学姐怎么看','PUBLISHED',0,@seed_time - INTERVAL 1720 MINUTE,@seed_time - INTERVAL 1720 MINUTE),
  (X'01a2d609ef84759595d77532d5c57cff',X'01a2d609ede4737e980baaafac09c916','求数分上往年期末','最好是近两三年的 回忆版也行 感谢','PUBLISHED',0,@seed_time - INTERVAL 409 MINUTE,@seed_time - INTERVAL 409 MINUTE),
  (X'01a2d609ef857331adcd0b373cd9be3d',X'01a2d609edcc71aeb9ad416de5ad5f67','Lean装完了打开一直转圈','右下角一直显示building，半个多小时了正常吗','PUBLISHED',0,@seed_time - INTERVAL 1824 MINUTE,@seed_time - INTERVAL 1824 MINUTE),
  (X'01a2d609ef8675d798fe40a00f3e9b06',X'01a2d609edf771faa10fda5c8cf474ff','苏州有做具身的组收本科生吗','大二，没发过论文，跟着做过一点仿真。寒假可以留校，想找个能长期待的组，求推荐','PUBLISHED',0,@seed_time - INTERVAL 272 MINUTE,@seed_time - INTERVAL 272 MINUTE),
  (X'01a2d609ef877545aab4391390dffce2',X'01a2d609edce714ba7ed95b0ef8a8f91','校报收稿','这期想做保研之后换方向的，有没有从工科转文科或者反过来的同学愿意聊聊？可以匿名，站内私信我就好','PUBLISHED',0,@seed_time - INTERVAL 952 MINUTE,@seed_time - INTERVAL 952 MINUTE),
  (X'01a2d609ef88725586710232ffd1137d',X'01a2d609eddc728083fdc9a8a55948b4','表征王那个视频有完整版吗','想看他讲JEPA的部分，搜到的全是前面那一句','PUBLISHED',0,@seed_time - INTERVAL 3248 MINUTE,@seed_time - INTERVAL 3248 MINUTE),
  (X'01a2d609ef8975cd92af61219c204d40',X'01a2d609edcf755993a4f174eb820003','大物斜面小车相对误差都多少啊','四组算下来都差不多低了两成。每次都是从静止放手开始计时的，数据放下面了。你们有这么大吗','PUBLISHED',0,@seed_time - INTERVAL 70 MINUTE,@seed_time - INTERVAL 70 MINUTE),
  (X'01a2d609ef8a7621981acb7350f935c2',X'01a2d609edd876888ebb8fe101ee7786','求问方志库在校外怎么进','图书馆点进去显示没有权限，在学校的时候能看的，有人遇到过吗','PUBLISHED',0,@seed_time - INTERVAL 692 MINUTE,@seed_time - INTERVAL 692 MINUTE),
  (X'01a2d609ef8b76cdbac640fc87ca7cf4',X'01a2d609eddd7055b5ecd0a6e057dffb','访谈转写大家会把语气词都打出来吗','导师让我把逐字稿附在毕设后面，受访者基本每句话中间都有好几个嗯、就是、然后。有点纠结删多少合适','PUBLISHED',0,@seed_time - INTERVAL 908 MINUTE,@seed_time - INTERVAL 908 MINUTE),
  (X'01a2d609ef8d73cd9adf98cbce9fbc99',X'01a2d609edcb772e9ce66bd8403ac105','软工答辩真的是随机抽吗','问问上过的学长学姐，抽一个人上去讲ppt还是老师随便点人问问题啊。前端我是一点没碰过','PUBLISHED',0,@seed_time - INTERVAL 56 MINUTE,@seed_time - INTERVAL 56 MINUTE),
  (X'01a2d609ef8e73db8d0378814fc86e90',X'01a2d609ede2775fb28c6330238e32be','求一个好用的把课件合并到一起的方法','老师发了二十几个ppt，有横的有竖的。开卷，想缩印到一页四张然后统一编页码，大家咋弄的','PUBLISHED',0,@seed_time - INTERVAL 1109 MINUTE,@seed_time - INTERVAL 1109 MINUTE),
  (X'01a2d609ef8f7589989af9aae719acc4',X'01a2d609ede57423bae1b63c8fef1fb5','28考研的看了今年的408还打算考吗','大三，没实习，只有一个比赛。之前是想寒假开始准备考研的，看完今年的题有点动摇了。主要怕万一没考上，大四再去找工作是不是就晚了
有没有边实习边考的学长学姐，想听听大家怎么安排时间的','PUBLISHED',0,@seed_time - INTERVAL 80 MINUTE,@seed_time - INTERVAL 80 MINUTE),
  (X'01a2d609ef9076fc885c0da080eda608',X'01a2d609edeb70b1b5e5a682e61e16bd','求扒带软件推荐','想把Lyria生成的一小段里的鼓单独提出来，试了两个网站都能听见贝斯声','PUBLISHED',0,@seed_time - INTERVAL 820 MINUTE,@seed_time - INTERVAL 820 MINUTE),
  (X'01a2d609ef91756899d45c8719c6778d',X'01a2d609edd673e8a202672e6bb973e3','【分完了】四组团还有人没吃晚饭吗','冬至包多了，煮好的白菜猪肉和玉米猪肉，自己带碗来拿。现在还有两盘','PUBLISHED',0,@seed_time - INTERVAL 437 MINUTE,@seed_time - INTERVAL 437 MINUTE),
  (X'01a2d609ef9273dcbffdae19d48425ff',X'01a2d609edf875259dce5b1329ccd116','大家都怎么和家里说的','考完我妈一直问能不能上，我真的不知道啊','PUBLISHED',0,@seed_time - INTERVAL 1507 MINUTE,@seed_time - INTERVAL 1507 MINUTE),
  (X'01a2d609ef93760e81b7c653640ac90f',X'01a2d609edcd72a3bdfa8bde4bbb63fa','国际金融最后要交纸质版吗','有人最后一节课听到了吗，我考完当天就走了，想问问能不能让同学带交','PUBLISHED',0,@seed_time - INTERVAL 179 MINUTE,@seed_time - INTERVAL 179 MINUTE),
  (X'01a2d609ef94708c853c596b297a48c5',X'01a2d609ede07077b1faed0636794008','建筑学的同学有出切割垫的吗','鼓楼收一块a2，脏点无所谓，别卷边就行','PUBLISHED',0,@seed_time - INTERVAL 623 MINUTE,@seed_time - INTERVAL 623 MINUTE),
  (X'01a2d609ef95741391fdea9b3c32797b',X'01a2d609edda7784905a5fc48f0a0f1f','勘误发在哪里了','有机化学周一上午的班，群里往上翻了半天没找到','PUBLISHED',0,@seed_time - INTERVAL 1130 MINUTE,@seed_time - INTERVAL 1130 MINUTE),
  (X'01a2d609ef967387b31398002daa4353',X'01a2d609edd27035bd0f9cedfe8713da','翻译作业那个ai使用说明','改一个词也要把整个对话截图放进去吗，我的附录已经比正文长了','PUBLISHED',0,@seed_time - INTERVAL 712 MINUTE,@seed_time - INTERVAL 712 MINUTE),
  (X'01a2d609ef987046aa8518ee6bd1a728',X'01a2d609edd775b38f1747b47a948533','【已收】仙林收个黑色大鼠标垫','60×40以上，纯黑的就行，10块左右我去拿','PUBLISHED',0,@seed_time - INTERVAL 235 MINUTE,@seed_time - INTERVAL 131 MINUTE),
  (X'01a2d609ef99708fa4ee2b7ce0fa3e32',X'01a2d609edf275dfb36a93820924b262','OpenAI那个BSD的消息有中文解读吗','求个数院低年级能看懂的，英文原文实在啃不动','PUBLISHED',0,@seed_time - INTERVAL 2305 MINUTE,@seed_time - INTERVAL 2305 MINUTE),
  (X'01a2d609ef9a73489eb6b2f48339a065',X'01a2d609edd47098aad9111a56a9dbcf','课程论文和上一届选题重了','刚知道去年有个学姐写过同一本书，切入点也差不多。已经写了四千多字了，还有三天交，要和老师说一声吗','PUBLISHED',0,@seed_time - INTERVAL 443 MINUTE,@seed_time - INTERVAL 443 MINUTE),
  (X'01a2d609ef9b741b930c048f634a48cc',X'01a2d609ede87490993ae3633227b7a7','简历上还写熟练使用ChatGPT吗','投产品实习，jd里面有一条是会用ai工具。想问下大家这一条一般怎么写','PUBLISHED',0,@seed_time - INTERVAL 1066 MINUTE,@seed_time - INTERVAL 1066 MINUTE),
  (X'01a2d609ef9c7559831f7ff106336257',X'01a2d609edec74b9bb90068f7afd5af8','学术人格的群码过期了','报名那天填了表没进群，现在再扫就过期了。有人能拉我一下吗？','PUBLISHED',0,@seed_time - INTERVAL 768 MINUTE,@seed_time - INTERVAL 768 MINUTE),
  (X'01a2d609ef9d77e6ba796c655f6487fd',X'01a2d609ede4737e980baaafac09c916','辅修想问下计组和操作系统先上哪个','只学过程设和数据结构，下学期专业课挺多的，两门肯定没法一起选。有一门还可能和必修撞一个小时。想问下哪门比较适合自己看书补啊','PUBLISHED',0,@seed_time - INTERVAL 238 MINUTE,@seed_time - INTERVAL 238 MINUTE),
  (X'01a2d609ef9e713ba6655d3803e18475',X'01a2d609edef74eebf5c21c15f13b228','仙林捡到一个考研文具袋','透明的，里面有准考证，已交给门卫了，在东门','PUBLISHED',0,@seed_time - INTERVAL 1682 MINUTE,@seed_time - INTERVAL 1682 MINUTE),
  (X'01a2d609ef9f7768a9e053cb06627742',X'01a2d609eddf7751813326b68f2ea113','大家觉得看不懂的证明算证明吗','前几天跟同学讨论Claude写的数学证明。假如Lean能过，也有人确认命题没写错，但是一直没人能把它讲明白，那算解决这个问题了吗？
我觉得算，同学觉得不算，想看看大家怎么想','PUBLISHED',0,@seed_time - INTERVAL 428 MINUTE,@seed_time - INTERVAL 428 MINUTE);

INSERT INTO post_tags(post_id,tag,slot) VALUES
  (X'01a2d609ef7870af94a3ddc6d929582f','具身智能',0),
  (X'01a2d609ef7870af94a3ddc6d929582f','Skydive',1),
  (X'01a2d609ef7870af94a3ddc6d929582f','苏州',2),
  (X'01a2d609ef79712d8dfea657dfd3405a','Claude',0),
  (X'01a2d609ef79712d8dfea657dfd3405a','生物学',1),
  (X'01a2d609ef79712d8dfea657dfd3405a','科研',2),
  (X'01a2d609ef7a7195ae2f73ab246de33b','数学',0),
  (X'01a2d609ef7a7195ae2f73ab246de33b','Lean',1),
  (X'01a2d609ef7a7195ae2f73ab246de33b','Claude',2),
  (X'01a2d609ef7b70ecb14f9f43d3673e3b','表征王',0),
  (X'01a2d609ef7b70ecb14f9f43d3673e3b','JEPA',1),
  (X'01a2d609ef7b70ecb14f9f43d3673e3b','组会',2),
  (X'01a2d609ef7c72c2b51493e454d8b9bb','生物学',0),
  (X'01a2d609ef7c72c2b51493e454d8b9bb','Claude',1),
  (X'01a2d609ef7d778db635b546651820bf','数学',0),
  (X'01a2d609ef7d778db635b546651820bf','OpenAI',1),
  (X'01a2d609ef7e749c913a5ca0d47bae50','浦口',0),
  (X'01a2d609ef7e749c913a5ca0d47bae50','剪辑',1),
  (X'01a2d609ef7f739683909bb6698d0028','AI',0),
  (X'01a2d609ef7f739683909bb6698d0028','论文',1),
  (X'01a2d609ef7f739683909bb6698d0028','署名',2),
  (X'01a2d609ef8070a9981736c0e35bcd76','仙林',0),
  (X'01a2d609ef8070a9981736c0e35bcd76','课设',1),
  (X'01a2d609ef817592a17e578fffccf2be','生物学',0),
  (X'01a2d609ef817592a17e578fffccf2be','AI',1),
  (X'01a2d609ef8374ac9e548a3a605663af','数学',0),
  (X'01a2d609ef8374ac9e548a3a605663af','AI',1),
  (X'01a2d609ef84759595d77532d5c57cff','期末周',0),
  (X'01a2d609ef84759595d77532d5c57cff','数学',1),
  (X'01a2d609ef857331adcd0b373cd9be3d','开源',0),
  (X'01a2d609ef857331adcd0b373cd9be3d','Lean',1),
  (X'01a2d609ef8675d798fe40a00f3e9b06','苏州',0),
  (X'01a2d609ef8675d798fe40a00f3e9b06','具身智能',1),
  (X'01a2d609ef877545aab4391390dffce2','校报',0),
  (X'01a2d609ef877545aab4391390dffce2','保研',1),
  (X'01a2d609ef88725586710232ffd1137d','JEPA',0),
  (X'01a2d609ef88725586710232ffd1137d','表征王',1),
  (X'01a2d609ef8975cd92af61219c204d40','物理',0),
  (X'01a2d609ef8975cd92af61219c204d40','期末周',1),
  (X'01a2d609ef8a7621981acb7350f935c2','历史',0),
  (X'01a2d609ef8a7621981acb7350f935c2','论文',1),
  (X'01a2d609ef8b76cdbac640fc87ca7cf4','毕设',0),
  (X'01a2d609ef8b76cdbac640fc87ca7cf4','访谈',1),
  (X'01a2d609ef8d73cd9adf98cbce9fbc99','期末周',0),
  (X'01a2d609ef8d73cd9adf98cbce9fbc99','答辩',1),
  (X'01a2d609ef8e73db8d0378814fc86e90','期末周',0),
  (X'01a2d609ef8e73db8d0378814fc86e90','打印',1),
  (X'01a2d609ef8f7589989af9aae719acc4','考研',0),
  (X'01a2d609ef8f7589989af9aae719acc4','秋招',1),
  (X'01a2d609ef9076fc885c0da080eda608','音乐',0),
  (X'01a2d609ef9076fc885c0da080eda608','AI',1),
  (X'01a2d609ef91756899d45c8719c6778d','冬至',0),
  (X'01a2d609ef91756899d45c8719c6778d','仙林',1),
  (X'01a2d609ef9273dcbffdae19d48425ff','考研',0),
  (X'01a2d609ef9273dcbffdae19d48425ff','树洞',1),
  (X'01a2d609ef93760e81b7c653640ac90f','期末周',0),
  (X'01a2d609ef93760e81b7c653640ac90f','鼓楼',1),
  (X'01a2d609ef94708c853c596b297a48c5','鼓楼',0),
  (X'01a2d609ef94708c853c596b297a48c5','闲置转让',1),
  (X'01a2d609ef95741391fdea9b3c32797b','期末周',0),
  (X'01a2d609ef95741391fdea9b3c32797b','化学',1),
  (X'01a2d609ef967387b31398002daa4353','翻译',0),
  (X'01a2d609ef967387b31398002daa4353','AI',1),
  (X'01a2d609ef987046aa8518ee6bd1a728','仙林',0),
  (X'01a2d609ef987046aa8518ee6bd1a728','闲置转让',1),
  (X'01a2d609ef99708fa4ee2b7ce0fa3e32','数学',0),
  (X'01a2d609ef99708fa4ee2b7ce0fa3e32','OpenAI',1),
  (X'01a2d609ef9a73489eb6b2f48339a065','论文',0),
  (X'01a2d609ef9a73489eb6b2f48339a065','期末周',1),
  (X'01a2d609ef9b741b930c048f634a48cc','AI',0),
  (X'01a2d609ef9b741b930c048f634a48cc','求职',1),
  (X'01a2d609ef9c7559831f7ff106336257','苏州',0),
  (X'01a2d609ef9c7559831f7ff106336257','学术人格',1),
  (X'01a2d609ef9d77e6ba796c655f6487fd','选课',0),
  (X'01a2d609ef9d77e6ba796c655f6487fd','辅修',1),
  (X'01a2d609ef9e713ba6655d3803e18475','仙林',0),
  (X'01a2d609ef9e713ba6655d3803e18475','失物招领',1),
  (X'01a2d609ef9f7768a9e053cb06627742','哲学',0),
  (X'01a2d609ef9f7768a9e053cb06627742','数学',1);

INSERT INTO posts(id,author_id,title,content,status,comments_closed,created_at,updated_at) VALUES
  (X'01a2d609efa0720191cc893aa6b48d9b',X'01a2d609edec74b9bb90068f7afd5af8','本科生课程','具身智能前沿技术正式更名具身智能科技发展史','PUBLISHED',0,@seed_time - INTERVAL 12 MINUTE,@seed_time - INTERVAL 12 MINUTE),
  (X'01a2d609efa1761f9829b7b4d710252d',X'01a2d609edf5740b8c1f54501073fcfd','看了gpt-ada，感觉学医是对的','看了gpt-ada，眩晕瘫坐了

感觉医生应该是最晚被ai替代的职业之一了

感觉决策还是得人来做（无论是从患者的信心还是背锅的角度看）

感觉人能背锅是不能被ai替代首要价值啊','PUBLISHED',0,@seed_time - INTERVAL 16 MINUTE,@seed_time - INTERVAL 2 MINUTE),
  (X'01a2d609efa37699bf9a4ec2b1ea220b',X'01a2d609edd775b38f1747b47a948533','ada拿花瓶那段有完整版吗','https://openai.com/zh-Hans-CN/index/voyager/
机器人那段，手腕凑过去看花瓶歪没歪那里，想看下原速要停多久。看剪辑感觉它反应比我还快','PUBLISHED',0,@seed_time - INTERVAL 38 MINUTE,@seed_time - INTERVAL 38 MINUTE),
  (X'01a2d609efa47329a3332a055a833ef6',X'01a2d609edee72fe9b4d9564a7f6437b','GPT-Ada 那个 RISC-V 核有代码吗','官网这个视频只看到仿真启动 Linux 的过程。想看看生成的 RTL，有人找到仓库或者附件吗？
https://openai.com/zh-Hans-CN/index/voyager/','PUBLISHED',0,@seed_time - INTERVAL 94 MINUTE,@seed_time - INTERVAL 94 MINUTE),
  (X'01a2d609efa573518f1a7352a620eb91',X'01a2d609edcc71aeb9ad416de5ad5f67','有拿到Voyager资格的学校吗','看了下 GPT-Ada 的介绍，写的是合作机构。我们学校这边有课题组在申请吗','PUBLISHED',0,@seed_time - INTERVAL 137 MINUTE,@seed_time - INTERVAL 137 MINUTE),
  (X'01a2d609efa67029920c156f26963777',X'01a2d609ede4737e980baaafac09c916','南京周边哪里适合晚上拍湖面','想拍参考图里这种有栈桥的夜景，之前去的地方一到晚上对岸的灯全亮了。能开车去，最好当天能回来','PUBLISHED',0,@seed_time - INTERVAL 27 MINUTE,@seed_time - INTERVAL 27 MINUTE),
  (X'01a2d609efa773c8bf1137ffc6e5b728',X'01a2d609edce714ba7ed95b0ef8a8f91','采访录音转文字大家用什么','普通话夹一点南京话 一共三个小时左右
飞书的免费时长用完了，求个便宜的','PUBLISHED',0,@seed_time - INTERVAL 268 MINUTE,@seed_time - INTERVAL 268 MINUTE),
  (X'01a2d609efa870308f0a27713d94d694',X'01a2d609edf771faa10fda5c8cf474ff','寒假实习只干一个月真有人要吗','看了一圈怎么全是三个月起步的，大三下有课也不能不回学校啊','PUBLISHED',0,@seed_time - INTERVAL 48 MINUTE,@seed_time - INTERVAL 48 MINUTE),
  (X'01a2d609efa9760c85f7907c66a253bd',X'01a2d609ede172f2b802a75a384c9b3d','求模电课后题答案','童诗白第五版，网上找到的第五章后面题号就对不上了','PUBLISHED',0,@seed_time - INTERVAL 5 MINUTE,@seed_time - INTERVAL 5 MINUTE),
  (X'01a2d609efaa719a91b6159fb7148f65',X'01a2d609ede07077b1faed0636794008','鼓楼这边哪家打印店还开着','要出两张a1，明早第一组评图。。','PUBLISHED',0,@seed_time - INTERVAL 310 MINUTE,@seed_time - INTERVAL 310 MINUTE),
  (X'01a2d609efab71819c01e5c245a70048',X'01a2d609edd577429fc65b0d484354fd','鼓楼有人捡到一本民诉吗','封皮上有咖啡印，里面夹了好几张打印的东西。可能在南园食堂也可能在教学楼，周四开卷要用😭','PUBLISHED',0,@seed_time - INTERVAL 24 MINUTE,@seed_time - INTERVAL 24 MINUTE),
  (X'01a2d609efad72328747d1345dc54236',X'01a2d609ede2775fb28c6330238e32be','评教能改吗','两门课名字很像我把意见写到另一门下面去了。。。。','PUBLISHED',0,@seed_time - INTERVAL 62 MINUTE,@seed_time - INTERVAL 62 MINUTE);

INSERT INTO post_tags(post_id,tag,slot) VALUES
  (X'01a2d609efa0720191cc893aa6b48d9b','GPT-Ada',0),
  (X'01a2d609efa0720191cc893aa6b48d9b','具身智能',1),
  (X'01a2d609efa1761f9829b7b4d710252d','GPT-Ada',0),
  (X'01a2d609efa1761f9829b7b4d710252d','树洞',1),
  (X'01a2d609efa1761f9829b7b4d710252d','学医',2),
  (X'01a2d609efa37699bf9a4ec2b1ea220b','GPT-Ada',0),
  (X'01a2d609efa37699bf9a4ec2b1ea220b','机器人',1),
  (X'01a2d609efa47329a3332a055a833ef6','GPT-Ada',0),
  (X'01a2d609efa47329a3332a055a833ef6','计组',1),
  (X'01a2d609efa47329a3332a055a833ef6','RISC-V',2),
  (X'01a2d609efa573518f1a7352a620eb91','Voyager',0),
  (X'01a2d609efa573518f1a7352a620eb91','GPT-Ada',1),
  (X'01a2d609efa67029920c156f26963777','摄影',0),
  (X'01a2d609efa67029920c156f26963777','南京',1),
  (X'01a2d609efa773c8bf1137ffc6e5b728','校报',0),
  (X'01a2d609efa773c8bf1137ffc6e5b728','AI',1),
  (X'01a2d609efa870308f0a27713d94d694','实习',0),
  (X'01a2d609efa870308f0a27713d94d694','苏州',1),
  (X'01a2d609efa9760c85f7907c66a253bd','期末周',0),
  (X'01a2d609efa9760c85f7907c66a253bd','模电',1),
  (X'01a2d609efaa719a91b6159fb7148f65','鼓楼',0),
  (X'01a2d609efaa719a91b6159fb7148f65','建筑',1),
  (X'01a2d609efab71819c01e5c245a70048','鼓楼',0),
  (X'01a2d609efab71819c01e5c245a70048','失物招领',1),
  (X'01a2d609efad72328747d1345dc54236','评教',0);

INSERT INTO files(id,uploader_id,purpose,relative_path,file_name,content_type,size,created_at) VALUES
  (X'01a2d609ee5977a390a1cb1fccae51c0',X'01a2d609edda7784905a5fc48f0a0f1f','POST','demo/thermo-files.png','thermo-files.png','image/png',23474,@seed_time - INTERVAL 19 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee5a74e1b44c5cc7bc46a8ed',X'01a2d609edec74b9bb90068f7afd5af8','POST','demo/entry-deadline.png','entry-deadline.png','image/png',38117,@seed_time - INTERVAL 41 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee5b775e941892f566ce4b6d',X'01a2d609edcd72a3bdfa8bde4bbb63fa','POST','demo/pexels-2323201.jpg','pexels-2323201.jpg','image/jpeg',88007,@seed_time - INTERVAL 715 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee5d72bcbecef1a28a8adca7',X'01a2d609edd673e8a202672e6bb973e3','POST','demo/course-review.png','course-review.png','image/png',24667,@seed_time - INTERVAL 305 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee5e70f4a3f137d93fcfcfba',X'01a2d609ede172f2b802a75a384c9b3d','POST','demo/serial-log.png','serial-log.png','image/png',63588,@seed_time - INTERVAL 861 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee5f765ab572f3d009b248b8',X'01a2d609edde715a9a8ade6de8934529','POST','demo/xianlin-detour.png','xianlin-detour.png','image/png',785860,@seed_time - INTERVAL 3360 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee6077798dcac0f12bbc7caa',X'01a2d609ede07077b1faed0636794008','POST','demo/pexels-6615070.jpg','pexels-6615070.jpg','image/jpeg',55539,@seed_time - INTERVAL 1187 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee61770a9391f44c4acd58b9',X'01a2d609edf17634a70e0189c7d72b6c','POST','demo/social-notes.png','social-notes.png','image/png',94194,@seed_time - INTERVAL 76 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee6275c0a05d6d4e70d6e406',X'01a2d609edcf755993a4f174eb820003','POST','demo/pexels-12174065.jpg','pexels-12174065.jpg','image/jpeg',103325,@seed_time - INTERVAL 2865 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee637347bef0ed7d72953961',X'01a2d609ede4737e980baaafac09c916','POST','demo/pexels-11488561.jpg','pexels-11488561.jpg','image/jpeg',97476,@seed_time - INTERVAL 782 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee6475be83f03ea8a2b1f414',X'01a2d609ede4737e980baaafac09c916','POST','demo/pexels-13218790.jpg','pexels-13218790.jpg','image/jpeg',317578,@seed_time - INTERVAL 782 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee657319a0b8555189aa4d4c',X'01a2d609edf875259dce5b1329ccd116','POST','demo/pexels-8848771.jpg','pexels-8848771.jpg','image/jpeg',100398,@seed_time - INTERVAL 398 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee67740cac848d9f6efb20ac',X'01a2d609edd9772b90eadd8dfd74d9fb','POST','demo/slices.png','slices.png','image/png',21606,@seed_time - INTERVAL 1773 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee6873c0978b3b047997a431',X'01a2d609edd37214b8d062bfb14b5198','POST','demo/pexels-16639510.jpg','pexels-16639510.jpg','image/jpeg',87104,@seed_time - INTERVAL 1325 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee6975468c43e7b546c83927',X'01a2d609ede172f2b802a75a384c9b3d','POST','demo/pexels-34228384.jpg','pexels-34228384.jpg','image/jpeg',93725,@seed_time - INTERVAL 2821 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee6a718a9d4458c91ea1af6b',X'01a2d609edee72fe9b4d9564a7f6437b','POST','demo/pexels-31061847.jpg','pexels-31061847.jpg','image/jpeg',85272,@seed_time - INTERVAL 3409 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee6b72f481768d5ac24e5f57',X'01a2d609edd775b38f1747b47a948533','POST','demo/pexels-5805490.jpg','pexels-5805490.jpg','image/jpeg',204395,@seed_time - INTERVAL 4558 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee6c715f9a144b24498840be',X'01a2d609edcf755993a4f174eb820003','POST','demo/pexels-3837743.jpg','pexels-3837743.jpg','image/jpeg',73919,@seed_time - INTERVAL 4690 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee6d758b8273ce6c1bd20fd8',X'01a2d609ede4737e980baaafac09c916','POST','demo/pexels-6271391.jpg','pexels-6271391.jpg','image/jpeg',108213,@seed_time - INTERVAL 15010 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee6e778f9424600aa9e19ac3',X'01a2d609ede172f2b802a75a384c9b3d','POST','demo/pexels-33194947.jpg','pexels-33194947.jpg','image/jpeg',291983,@seed_time - INTERVAL 6022 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee6f735d88e7d7b04c7c8445',X'01a2d609edf17634a70e0189c7d72b6c','POST','demo/pexels-35173632.jpg','pexels-35173632.jpg','image/jpeg',154415,@seed_time - INTERVAL 1480 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee707313b1d0a80af1a3cfb1',X'01a2d609edcd72a3bdfa8bde4bbb63fa','POST','demo/course-dates.png','course-dates.png','image/png',35468,@seed_time - INTERVAL 141 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee7270919f3b4a851c887324',X'01a2d609ede372e6ac944653ff12f19e','POST','demo/pexels-36121158.jpg','pexels-36121158.jpg','image/jpeg',117184,@seed_time - INTERVAL 187 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee7370a3b45f5d38adec2aa9',X'01a2d609edd775b38f1747b47a948533','POST','demo/layout.png','layout.png','image/png',17102,@seed_time - INTERVAL 4598 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee7477ad862300b3e1a7b8e6',X'01a2d609edeb70b1b5e5a682e61e16bd','POST','demo/pexels-3945697.jpg','pexels-3945697.jpg','image/jpeg',44845,@seed_time - INTERVAL 3318 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee7577d9834dcaac22741832',X'01a2d609edde715a9a8ade6de8934529','POST','demo/pexels-7529339.jpg','pexels-7529339.jpg','image/jpeg',45094,@seed_time - INTERVAL 568 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee767724aa259e5cc67b4204',X'01a2d609eddc728083fdc9a8a55948b4','POST','demo/ijepa-fig3.png','ijepa-fig3.png','image/png',162905,@seed_time - INTERVAL 183 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee77778790eeac8145636bc4',X'01a2d609edcd72a3bdfa8bde4bbb63fa','POST','demo/pexels-965343.jpg','pexels-965343.jpg','image/jpeg',46926,@seed_time - INTERVAL 63 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee7872f9bbe5a447064275bc',X'01a2d609ede2775fb28c6330238e32be','POST','demo/notes-plan.png','notes-plan.png','image/png',67092,@seed_time - INTERVAL 841 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee7974caaa3171c5f6393fd5',X'01a2d609edd37214b8d062bfb14b5198','POST','demo/pexels-34222121.jpg','pexels-34222121.jpg','image/jpeg',174154,@seed_time - INTERVAL 201 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee7b708ab017537b1e9aa475',X'01a2d609edee72fe9b4d9564a7f6437b','POST','demo/pexels-5691664.jpg','pexels-5691664.jpg','image/jpeg',59823,@seed_time - INTERVAL 93 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee7c727d966262fdee04f040',X'01a2d609edcc71aeb9ad416de5ad5f67','POST','demo/pexels-4792717.jpg','pexels-4792717.jpg','image/jpeg',64383,@seed_time - INTERVAL 620 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee7d77c4938e2b336739e9b5',X'01a2d609edf473a1a418c156204c4aff','POST','demo/pexels-12849432.jpg','pexels-12849432.jpg','image/jpeg',117878,@seed_time - INTERVAL 9 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee7e76929e693e5ce8ed3fd4',X'01a2d609edf473a1a418c156204c4aff','POST','demo/pexels-215275.jpg','pexels-215275.jpg','image/jpeg',187708,@seed_time - INTERVAL 9 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee7f734bbf26fc373bd118d6',X'01a2d609eddc728083fdc9a8a55948b4','POST','demo/accuracy.png','accuracy.png','image/png',48148,@seed_time - INTERVAL 1247 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee8076628d79c0abf1982bb1',X'01a2d609edcf755993a4f174eb820003','POST','demo/pexels-7602601.jpg','pexels-7602601.jpg','image/jpeg',38228,@seed_time - INTERVAL 1496 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee81738888557aafeb8212e5',X'01a2d609edd876888ebb8fe101ee7786','POST','demo/pexels-6370358.jpg','pexels-6370358.jpg','image/jpeg',52439,@seed_time - INTERVAL 1770 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee8271f7872009007f0de026',X'01a2d609edcb772e9ce66bd8403ac105','POST','demo/schedules.png','schedules.png','image/png',62371,@seed_time - INTERVAL 3245 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee8371e1b213bbc7a16ebe32',X'01a2d609edeb70b1b5e5a682e61e16bd','POST','demo/pexels-6052307.jpg','pexels-6052307.jpg','image/jpeg',121654,@seed_time - INTERVAL 10295 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee857243a12e3262ac2e27b7',X'01a2d609edcf755993a4f174eb820003','POST','demo/incline.png','incline.png','image/png',50945,@seed_time - INTERVAL 70 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee867770b0de5416bb85efd9',X'01a2d609edd673e8a202672e6bb973e3','POST','demo/pexels-19021561.jpg','pexels-19021561.jpg','image/jpeg',144378,@seed_time - INTERVAL 437 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee87705fbeaa8cafedb8996d',X'01a2d609edd775b38f1747b47a948533','POST','demo/voyager-vase.webp','voyager-vase.webp','image/webp',119278,@seed_time - INTERVAL 38 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee88763284ebc093372a37d6',X'01a2d609edee72fe9b4d9564a7f6437b','POST','demo/voyager-riscv.webp','voyager-riscv.webp','image/webp',78876,@seed_time - INTERVAL 94 MINUTE - INTERVAL 30 SECOND),
  (X'01a2d609ee897449ba8ba576a953a47d',X'01a2d609ede4737e980baaafac09c916','POST','demo/pexels-414612.jpg','pexels-414612.jpg','image/jpeg',118458,@seed_time - INTERVAL 27 MINUTE - INTERVAL 30 SECOND);

INSERT INTO post_files(post_id,file_id,sort_order) VALUES
  (X'01a2d609eee4765898992cdda13edcfb',X'01a2d609ee5977a390a1cb1fccae51c0',0),
  (X'01a2d609eee872f39f8b7d1d1d544cbf',X'01a2d609ee5a74e1b44c5cc7bc46a8ed',0),
  (X'01a2d609eef07755ab6ae0958803d5a6',X'01a2d609ee5b775e941892f566ce4b6d',0),
  (X'01a2d609eef672a5be25dd8278a02423',X'01a2d609ee5d72bcbecef1a28a8adca7',0),
  (X'01a2d609eef97206b63bf242d0ff182a',X'01a2d609ee5e70f4a3f137d93fcfcfba',0),
  (X'01a2d609eefc70739e35c242b44145f1',X'01a2d609ee5f765ab572f3d009b248b8',0),
  (X'01a2d609ef0070dcb7bf7c08f316d58c',X'01a2d609ee6077798dcac0f12bbc7caa',0),
  (X'01a2d609ef027542b31e9f57188fb532',X'01a2d609ee61770a9391f44c4acd58b9',0),
  (X'01a2d609ef05739fbce521a2aedde80f',X'01a2d609ee6275c0a05d6d4e70d6e406',0),
  (X'01a2d609ef0677c7897b253fa5204341',X'01a2d609ee637347bef0ed7d72953961',0),
  (X'01a2d609ef0677c7897b253fa5204341',X'01a2d609ee6475be83f03ea8a2b1f414',1),
  (X'01a2d609ef0a735f97fa4a013c2faa86',X'01a2d609ee657319a0b8555189aa4d4c',0),
  (X'01a2d609ef0b74f4b7f2c27583d7ea40',X'01a2d609ee67740cac848d9f6efb20ac',0),
  (X'01a2d609ef1670229d68754db1a99a6f',X'01a2d609ee6873c0978b3b047997a431',0),
  (X'01a2d609ef1971658fe40e7236b941e0',X'01a2d609ee6975468c43e7b546c83927',0),
  (X'01a2d609ef1d734ba35aa75286ecd769',X'01a2d609ee6a718a9d4458c91ea1af6b',0),
  (X'01a2d609ef2472db87e4d55fed5c95e7',X'01a2d609ee6b72f481768d5ac24e5f57',0),
  (X'01a2d609ef29718689f00fc58ad49387',X'01a2d609ee6c715f9a144b24498840be',0),
  (X'01a2d609ef2e71dfa59bf85d57f279a7',X'01a2d609ee6d758b8273ce6c1bd20fd8',0),
  (X'01a2d609ef3570a6882f3e2c65057008',X'01a2d609ee6e778f9424600aa9e19ac3',0),
  (X'01a2d609ef3b718d9d781d945babf769',X'01a2d609ee6f735d88e7d7b04c7c8445',0),
  (X'01a2d609ef3d76daa6f354d940f4a240',X'01a2d609ee707313b1d0a80af1a3cfb1',0),
  (X'01a2d609ef4073cd9dde2c58c0d55289',X'01a2d609ee7270919f3b4a851c887324',0),
  (X'01a2d609ef4177c58e971cf4e01f49ec',X'01a2d609ee7370a3b45f5d38adec2aa9',0),
  (X'01a2d609ef4477cd99daae4da4231c5b',X'01a2d609ee7477ad862300b3e1a7b8e6',0),
  (X'01a2d609ef45715b93a0fc26cb89abd7',X'01a2d609ee7577d9834dcaac22741832',0),
  (X'01a2d609ef4974a099f4ca5456c5e0c9',X'01a2d609ee767724aa259e5cc67b4204',0),
  (X'01a2d609ef4b7288a45f592e917938de',X'01a2d609ee77778790eeac8145636bc4',0),
  (X'01a2d609ef4d764f9f2e61cae3440fc0',X'01a2d609ee7872f9bbe5a447064275bc',0),
  (X'01a2d609ef50711f9f76a1524929d1e9',X'01a2d609ee7974caaa3171c5f6393fd5',0),
  (X'01a2d609ef5575329203500a636c10a7',X'01a2d609ee7b708ab017537b1e9aa475',0),
  (X'01a2d609ef5a750485370b0c1b5953cd',X'01a2d609ee7c727d966262fdee04f040',0),
  (X'01a2d609ef5e76ec811b954afc55d525',X'01a2d609ee7d77c4938e2b336739e9b5',0),
  (X'01a2d609ef5e76ec811b954afc55d525',X'01a2d609ee7e76929e693e5ce8ed3fd4',1),
  (X'01a2d609ef60716a818cebf21334a1c6',X'01a2d609ee7f734bbf26fc373bd118d6',0),
  (X'01a2d609ef62709695e282425c3beb5a',X'01a2d609ee8076628d79c0abf1982bb1',0),
  (X'01a2d609ef6674c5afa1b2e49ad42a31',X'01a2d609ee81738888557aafeb8212e5',0),
  (X'01a2d609ef6b7695bb360648ba2726db',X'01a2d609ee8271f7872009007f0de026',0),
  (X'01a2d609ef76762e8393dd839ac35998',X'01a2d609ee8371e1b213bbc7a16ebe32',0),
  (X'01a2d609ef8975cd92af61219c204d40',X'01a2d609ee857243a12e3262ac2e27b7',0),
  (X'01a2d609ef91756899d45c8719c6778d',X'01a2d609ee867770b0de5416bb85efd9',0),
  (X'01a2d609efa37699bf9a4ec2b1ea220b',X'01a2d609ee87705fbeaa8cafedb8996d',0),
  (X'01a2d609efa47329a3332a055a833ef6',X'01a2d609ee88763284ebc093372a37d6',0),
  (X'01a2d609efa67029920c156f26963777',X'01a2d609ee897449ba8ba576a953a47d',0);

INSERT INTO replies(id,post_id,author_id,parent_reply_id,root_reply_id,content,created_at) VALUES
  (X'01a2d609f03f73d18b6b3197fbe915d8',X'01a2d609eedf74c4bfaed947a90a764d',X'01a2d609edcc71aeb9ad416de5ad5f67',NULL,NULL,'我今天坐的那张长桌，底下有个开关，得弯腰看',@seed_time - INTERVAL 6162 MINUTE),
  (X'01a2d609f040772ca3414fcb7cd6a32f',X'01a2d609eedf74c4bfaed947a90a764d',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609f03f73d18b6b3197fbe915d8',X'01a2d609f03f73d18b6b3197fbe915d8','！！一直以为是坏的',@seed_time - INTERVAL 4868 MINUTE),
  (X'01a2d609f0417466887c87a942c20fd0',X'01a2d609eedf74c4bfaed947a90a764d',X'01a2d609edce714ba7ed95b0ef8a8f91',NULL,NULL,'方向是不是反了，我从电梯出来窗在右边啊',@seed_time - INTERVAL 3846 MINUTE),
  (X'01a2d609f04371bea783f97b57a5c785',X'01a2d609eedf74c4bfaed947a90a764d',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609f0417466887c87a942c20fd0',X'01a2d609f0417466887c87a942c20fd0','我坐在里面朝门画的，你把手机转半圈',@seed_time - INTERVAL 3038 MINUTE),
  (X'01a2d609f04473f98235c78b1c8217d2',X'01a2d609eee076b4846fcdb152c6514d',X'01a2d609edd876888ebb8fe101ee7786',NULL,NULL,'想要 请看下私信',@seed_time - INTERVAL 295 MINUTE),
  (X'01a2d609f04574a88fdeeff7e4412e49',X'01a2d609eee076b4846fcdb152c6514d',X'01a2d609ede87490993ae3633227b7a7',NULL,NULL,'单收下册行不',@seed_time - INTERVAL 159 MINUTE),
  (X'01a2d609f04677e98610421caafb31ae',X'01a2d609eee076b4846fcdb152c6514d',X'01a2d609edd47098aad9111a56a9dbcf',X'01a2d609f04574a88fdeeff7e4412e49',X'01a2d609f04574a88fdeeff7e4412e49','前面同学两本都要了 sry',@seed_time - INTERVAL 124 MINUTE),
  (X'01a2d609f0477791bca8a17e13c7f1e2',X'01a2d609eee37516b039198805fb5921',X'01a2d609ede57423bae1b63c8fef1fb5',NULL,NULL,'我打算等出分了',@seed_time - INTERVAL 24 MINUTE),
  (X'01a2d609f04872b98969a5aa693e8081',X'01a2d609eee37516b039198805fb5921',X'01a2d609edd673e8a202672e6bb973e3',NULL,NULL,'在复习期末',@seed_time - INTERVAL 20 MINUTE),
  (X'01a2d609f049773b9ce0c56a6521ae1f',X'01a2d609eee37516b039198805fb5921',X'01a2d609ede7775a809cbb9ad71a9956',X'01a2d609f0477791bca8a17e13c7f1e2',X'01a2d609f0477791bca8a17e13c7f1e2','我昨天没忍住看了道大题 现在有点后悔',@seed_time - INTERVAL 9 MINUTE),
  (X'01a2d609f04b73e4a73e6612815bc79e',X'01a2d609eee4765898992cdda13edcfb',X'01a2d609ede4737e980baaafac09c916',NULL,NULL,'马一下',@seed_time - INTERVAL 15 MINUTE),
  (X'01a2d609f04c72ba91da31607c8139bb',X'01a2d609eee4765898992cdda13edcfb',X'01a2d609edda7784905a5fc48f0a0f1f',NULL,NULL,'手机上搜「以下是笔者」能跳到那层',@seed_time - INTERVAL 7 MINUTE),
  (X'01a2d609f04d7360be8f51a1a9aeafbb',X'01a2d609eee67613849a158bc91e7b6d',X'01a2d609ede9701b9b59c44370d19158',NULL,NULL,'是',@seed_time - INTERVAL 26 MINUTE),
  (X'01a2d609f04e70baac9f9fb0f53aa85b',X'01a2d609eee67613849a158bc91e7b6d',X'01a2d609edd47098aad9111a56a9dbcf',NULL,NULL,'不知道 我的一半答案都是B',@seed_time - INTERVAL 21 MINUTE),
  (X'01a2d609f04f7008b1fd59d0f67ce0ee',X'01a2d609eee67613849a158bc91e7b6d',X'01a2d609eddd7055b5ecd0a6e057dffb',X'01a2d609f04e70baac9f9fb0f53aa85b',X'01a2d609f04e70baac9f9fb0f53aa85b','我也有一套全是b的！还以为是我prompt的问题',@seed_time - INTERVAL 10 MINUTE),
  (X'01a2d609f050749fb97427bf11cbe8af',X'01a2d609eee77178b2b138c5dbccf8af',X'01a2d609edd47098aad9111a56a9dbcf',NULL,NULL,'哈哈哈哈哈我也是',@seed_time - INTERVAL 385 MINUTE),
  (X'01a2d609f05174f0a98133cc1a8e646d',X'01a2d609eee77178b2b138c5dbccf8af',X'01a2d609eded710888559b5ce85556d8',NULL,NULL,'全程拼音',@seed_time - INTERVAL 380 MINUTE),
  (X'01a2d609f05277b0a5320de708c4d897',X'01a2d609eee77178b2b138c5dbccf8af',X'01a2d609ede372e6ac944653ff12f19e',NULL,NULL,'我写的matchmaker 后面红线不会写了',@seed_time - INTERVAL 233 MINUTE),
  (X'01a2d609f0547425b5289ea80950e99d',X'01a2d609eee872f39f8b7d1d1d544cbf',X'01a2d609edee72fe9b4d9564a7f6437b',NULL,NULL,'我们交的横版',@seed_time - INTERVAL 33 MINUTE),
  (X'01a2d609f055759f879ebaee73400d18',X'01a2d609eee872f39f8b7d1d1d544cbf',X'01a2d609edec74b9bb90068f7afd5af8',X'01a2d609f0547425b5289ea80950e99d',X'01a2d609f0547425b5289ea80950e99d','好嘞',@seed_time - INTERVAL 24 MINUTE),
  (X'01a2d609f05674e6862b2deac1def473',X'01a2d609eee97050baa4c07f9b671343',X'01a2d609edde715a9a8ade6de8934529',NULL,NULL,'早上几点得起啊这',@seed_time - INTERVAL 147 MINUTE),
  (X'01a2d609f0577319b9e04a99f10bd76d',X'01a2d609eee97050baa4c07f9b671343',X'01a2d609edf473a1a418c156204c4aff',X'01a2d609f05674e6862b2deac1def473',X'01a2d609f05674e6862b2deac1def473','六点多吧',@seed_time - INTERVAL 110 MINUTE),
  (X'01a2d609f058746592bf3aa5ccdcc905',X'01a2d609eee97050baa4c07f9b671343',X'01a2d609edcd72a3bdfa8bde4bbb63fa',NULL,NULL,'我上一份差不多这个距离，坚持了两周辞了',@seed_time - INTERVAL 9 MINUTE),
  (X'01a2d609f05971aa9d6e4bb5d0385b61',X'01a2d609eeeb708a9b20f22e9e400972',X'01a2d609eddc728083fdc9a8a55948b4',NULL,NULL,'我也觉得 昨晚开着让它自己改了一会儿 没看住',@seed_time - INTERVAL 122 MINUTE),
  (X'01a2d609f05a77d0bca772386cc9d151',X'01a2d609eeec72ab8d5baa2113b80ce6',X'01a2d609edf376199ccccd14d4d10cb6',NULL,NULL,'食堂那个绿的是韭菜',@seed_time - INTERVAL 266 MINUTE),
  (X'01a2d609f05b766ca43a7372a402ca43',X'01a2d609eeed703c80d95cc7c9f4fdce',X'01a2d609edf275dfb36a93820924b262',NULL,NULL,'书架要了 能留到明晚吗',@seed_time - INTERVAL 328 MINUTE),
  (X'01a2d609f05d72cc929cac3aebdc735d',X'01a2d609eeed703c80d95cc7c9f4fdce',X'01a2d609ede57423bae1b63c8fef1fb5',X'01a2d609f05b766ca43a7372a402ca43',X'01a2d609f05b766ca43a7372a402ca43','行',@seed_time - INTERVAL 259 MINUTE),
  (X'01a2d609f05e7733a87451335f56372e',X'01a2d609eeed703c80d95cc7c9f4fdce',X'01a2d609ede9701b9b59c44370d19158',NULL,NULL,'只要肖四能拿吗',@seed_time - INTERVAL 205 MINUTE),
  (X'01a2d609f05f720fb9866f291416e91d',X'01a2d609eeed703c80d95cc7c9f4fdce',X'01a2d609ede57423bae1b63c8fef1fb5',X'01a2d609f05e7733a87451335f56372e',X'01a2d609f05e7733a87451335f56372e','可以，里面有张蓝色的便签帮我抽出来留着',@seed_time - INTERVAL 162 MINUTE),
  (X'01a2d609f06070d0b48e698007d7684e',X'01a2d609eeed703c80d95cc7c9f4fdce',X'01a2d609edf275dfb36a93820924b262',X'01a2d609f05b766ca43a7372a402ca43',X'01a2d609f05b766ca43a7372a402ca43','不好意思我室友有了 让给楼下',@seed_time - INTERVAL 128 MINUTE),
  (X'01a2d609f0617094b45089514b50e5a4',X'01a2d609eeed703c80d95cc7c9f4fdce',X'01a2d609edea75ea99bd3cbe86dec8e0',X'01a2d609f06070d0b48e698007d7684e',X'01a2d609f05b766ca43a7372a402ca43','排一下书架',@seed_time - INTERVAL 101 MINUTE),
  (X'01a2d609f06276499d1be09007d84c1d',X'01a2d609eeed703c80d95cc7c9f4fdce',X'01a2d609ede57423bae1b63c8fef1fb5',X'01a2d609f0617094b45089514b50e5a4',X'01a2d609f05b766ca43a7372a402ca43','来吧',@seed_time - INTERVAL 80 MINUTE),
  (X'01a2d609f06372debac4ab032b89776f',X'01a2d609eeee76549b777f7af3fbec6a',X'01a2d609edcc71aeb9ad416de5ad5f67',NULL,NULL,'作业要求写没写',@seed_time - INTERVAL 267 MINUTE),
  (X'01a2d609f0647236a9c952775daae475',X'01a2d609eeee76549b777f7af3fbec6a',X'01a2d609edee72fe9b4d9564a7f6437b',X'01a2d609f06372debac4ab032b89776f',X'01a2d609f06372debac4ab032b89776f','没写 要有一定工作量',@seed_time - INTERVAL 107 MINUTE),
  (X'01a2d609f06576d48fb55fd758a818e3',X'01a2d609eeee76549b777f7af3fbec6a',X'01a2d609eddc728083fdc9a8a55948b4',NULL,NULL,'那你们可以都试下啊 刚好多一组对比',@seed_time - INTERVAL 6 MINUTE),
  (X'01a2d609f067713b88dd739cb8fb4e93',X'01a2d609eef07755ab6ae0958803d5a6',X'01a2d609edd07742bfba8857867d0ebc',NULL,NULL,'什么口味',@seed_time - INTERVAL 565 MINUTE),
  (X'01a2d609f068729193243168e00c9a84',X'01a2d609eef07755ab6ae0958803d5a6',X'01a2d609edcd72a3bdfa8bde4bbb63fa',X'01a2d609f067713b88dd739cb8fb4e93',X'01a2d609f067713b88dd739cb8fb4e93','想吃草莓的 也可以换',@seed_time - INTERVAL 446 MINUTE),
  (X'01a2d609f06970139497b657dd9ec8b3',X'01a2d609eef07755ab6ae0958803d5a6',X'01a2d609ede372e6ac944653ff12f19e',X'01a2d609f068729193243168e00c9a84',X'01a2d609f067713b88dd739cb8fb4e93','草莓可以',@seed_time - INTERVAL 353 MINUTE),
  (X'01a2d609f06a77ad8ca08cf7e8c79e47',X'01a2d609eef07755ab6ae0958803d5a6',X'01a2d609edd07742bfba8857867d0ebc',X'01a2d609f068729193243168e00c9a84',X'01a2d609f067713b88dd739cb8fb4e93','算我一个！',@seed_time - INTERVAL 278 MINUTE),
  (X'01a2d609f06b746fa72e36689b295ad5',X'01a2d609eef270bdb52b92441c07d42d',X'01a2d609edcb772e9ce66bd8403ac105',NULL,NULL,'本科的通知上写的是1月8号下午五点',@seed_time - INTERVAL 246 MINUTE),
  (X'01a2d609f06c77f3b1bf8bcc3ea50ddd',X'01a2d609eef270bdb52b92441c07d42d',X'01a2d609edcd72a3bdfa8bde4bbb63fa',NULL,NULL,'11号十点才开始选，排得出来也不一定选得上',@seed_time - INTERVAL 194 MINUTE),
  (X'01a2d609f06d75ce9a86a101e50578fb',X'01a2d609eef270bdb52b92441c07d42d',X'01a2d609edd27035bd0f9cedfe8713da',X'01a2d609f06c77f3b1bf8bcc3ea50ddd',X'01a2d609f06c77f3b1bf8bcc3ea50ddd','那我先说三天吧',@seed_time - INTERVAL 153 MINUTE),
  (X'01a2d609f06e70779ed60fc6ff4adb08',X'01a2d609eef3715394aed2c6071c5356',X'01a2d609edcf755993a4f174eb820003',NULL,NULL,'去年我们考完凑的那份吗？背面两道证明，文件名带补档',@seed_time - INTERVAL 514 MINUTE),
  (X'01a2d609f06f7354bf86b705bf64c4d9',X'01a2d609eef3715394aed2c6071c5356',X'01a2d609edd9772b90eadd8dfd74d9fb',X'01a2d609f06e70779ed60fc6ff4adb08',X'01a2d609f06e70779ed60fc6ff4adb08','找到了！！补档居然在精华消息里',@seed_time - INTERVAL 406 MINUTE),
  (X'01a2d609f07175f6be8df75ca8712025',X'01a2d609eef3715394aed2c6071c5356',X'01a2d609ede57423bae1b63c8fef1fb5',NULL,NULL,'蹲下有解析的吗',@seed_time - INTERVAL 320 MINUTE),
  (X'01a2d609f0727636814797d403ca66bf',X'01a2d609eef3715394aed2c6071c5356',X'01a2d609edd9772b90eadd8dfd74d9fb',X'01a2d609f07175f6be8df75ca8712025',X'01a2d609f07175f6be8df75ca8712025','我把我做的先写在楼下，第二问不一定对',@seed_time - INTERVAL 253 MINUTE),
  (X'01a2d609f07376a6b34f887f05db4350',X'01a2d609eef3715394aed2c6071c5356',X'01a2d609edd9772b90eadd8dfd74d9fb',X'01a2d609f0727636814797d403ca66bf',X'01a2d609f07175f6be8df75ca8712025','先证两个特征子空间交只有零向量，再看维数之和',@seed_time - INTERVAL 200 MINUTE),
  (X'01a2d609f0747556aebdcd1b262c7ec4',X'01a2d609eef474ab8a2c131445007e58',X'01a2d609edd37214b8d062bfb14b5198',NULL,NULL,'后座那种对吧',@seed_time - INTERVAL 180 MINUTE),
  (X'01a2d609f0757383ac4541ffc52d832d',X'01a2d609eef474ab8a2c131445007e58',X'01a2d609edcf755993a4f174eb820003',X'01a2d609f0747556aebdcd1b262c7ec4',X'01a2d609f0747556aebdcd1b262c7ec4','嗯 不挂车把的',@seed_time - INTERVAL 150 MINUTE),
  (X'01a2d609f07674b19e5669160d6f73b1',X'01a2d609eef57663843eb037a51e11e1',X'01a2d609edd775b38f1747b47a948533',NULL,NULL,'扫雷',@seed_time - INTERVAL 381 MINUTE),
  (X'01a2d609f077721d8d8fe95bfb094968',X'01a2d609eef57663843eb037a51e11e1',X'01a2d609eded710888559b5ce85556d8',NULL,NULL,'杀戮尖塔',@seed_time - INTERVAL 301 MINUTE),
  (X'01a2d609f07875848d992038bf08497c',X'01a2d609eef57663843eb037a51e11e1',X'01a2d609edf275dfb36a93820924b262',X'01a2d609f077721d8d8fe95bfb094968',X'01a2d609f077721d8d8fe95bfb094968','你这是要我挂科',@seed_time - INTERVAL 238 MINUTE),
  (X'01a2d609f07971d19daa29e7c779633a',X'01a2d609eef672a5be25dd8278a02423',X'01a2d609ede2775fb28c6330238e32be',NULL,NULL,'谢谢提醒，我还有门短课忘了',@seed_time - INTERVAL 241 MINUTE),
  (X'01a2d609f07a7430be60ac3c7a5ddf45',X'01a2d609eef770e4851b4d473f72db74',X'01a2d609eddd7055b5ecd0a6e057dffb',NULL,NULL,'0',@seed_time - INTERVAL 99 MINUTE),
  (X'01a2d609f07c709da3b75b04d461ae65',X'01a2d609eef770e4851b4d473f72db74',X'01a2d609edd577429fc65b0d484354fd',NULL,NULL,'0',@seed_time - INTERVAL 56 MINUTE),
  (X'01a2d609f07d74209abd9bf583597b5b',X'01a2d609eef770e4851b4d473f72db74',X'01a2d609edcd72a3bdfa8bde4bbb63fa',NULL,NULL,'用学校的够了',@seed_time - INTERVAL 47 MINUTE),
  (X'01a2d609f07e763ca1e6e7d8c526fe86',X'01a2d609eef770e4851b4d473f72db74',X'01a2d609ede87490993ae3633227b7a7',X'01a2d609f07d74209abd9bf583597b5b',X'01a2d609f07d74209abd9bf583597b5b','学校的在哪进啊',@seed_time - INTERVAL 43 MINUTE),
  (X'01a2d609f07f765e96b0889ce76547e3',X'01a2d609eef97206b63bf242d0ff182a',X'01a2d609edd775b38f1747b47a948533',NULL,NULL,'有可能是定时刷新，不管有没有数据都会把上次的值写进去',@seed_time - INTERVAL 680 MINUTE),
  (X'01a2d609f080729fbd8ed766dcb83ae7',X'01a2d609eef97206b63bf242d0ff182a',X'01a2d609ede172f2b802a75a384c9b3d',X'01a2d609f07f765e96b0889ce76547e3',X'01a2d609f07f765e96b0889ce76547e3','是有个定时器，刚刚去看了下',@seed_time - INTERVAL 537 MINUTE),
  (X'01a2d609f0817638b0d7750e41a56ca6',X'01a2d609eef97206b63bf242d0ff182a',X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609f080729fbd8ed766dcb83ae7',X'01a2d609f07f765e96b0889ce76547e3','看看断开的时候清没清缓存',@seed_time - INTERVAL 425 MINUTE),
  (X'01a2d609f08270be98eee524c851f918',X'01a2d609eef97206b63bf242d0ff182a',X'01a2d609ede172f2b802a75a384c9b3d',X'01a2d609f0817638b0d7750e41a56ca6',X'01a2d609f07f765e96b0889ce76547e3','没清，已经改了 谢谢',@seed_time - INTERVAL 335 MINUTE),
  (X'01a2d609f08377d0a11a9bf37f7dc230',X'01a2d609eefa73b094bd124d0cd512aa',X'01a2d609eded710888559b5ce85556d8',NULL,NULL,'我戴耳机听听，发我',@seed_time - INTERVAL 119 MINUTE),
  (X'01a2d609f0857081a4c26f71032d8432',X'01a2d609eefb75ef99cbb698a31ee51e',X'01a2d609edcd72a3bdfa8bde4bbb63fa',NULL,NULL,'求一个不含剧透的评价 值不值得去看IMAX',@seed_time - INTERVAL 1136 MINUTE),
  (X'01a2d609f086714aac8b18cf07c05c7b',X'01a2d609eefb75ef99cbb698a31ee51e',X'01a2d609ede372e6ac944653ff12f19e',X'01a2d609f0857081a4c26f71032d8432',X'01a2d609f0857081a4c26f71032d8432','我觉得值得，别买头三排',@seed_time - INTERVAL 897 MINUTE),
  (X'01a2d609f08775dab4098afc41fc7fcd',X'01a2d609eefc70739e35c242b44145f1',X'01a2d609edd37214b8d062bfb14b5198',NULL,NULL,'保卫处通知说东门西门正常开',@seed_time - INTERVAL 3282 MINUTE),
  (X'01a2d609f08871b993558ddfbfb11a3e',X'01a2d609eefd770787633be7bcf880ce',X'01a2d609eddf7751813326b68f2ea113',NULL,NULL,'可以就先聊晚饭呀',@seed_time - INTERVAL 585 MINUTE),
  (X'01a2d609f08977f99460cc0596a44164',X'01a2d609eefd770787633be7bcf880ce',X'01a2d609edef74eebf5c21c15f13b228',NULL,NULL,'我爸给我发了条鱼，说这两天钓的等我回家吃。咱先回家',@seed_time - INTERVAL 462 MINUTE),
  (X'01a2d609f08a754c8de33b0f312acbc8',X'01a2d609eefe73428b2535f10678cbd2',X'01a2d609edcd72a3bdfa8bde4bbb63fa',NULL,NULL,'救命 我光看文字都在扣脚',@seed_time - INTERVAL 1988 MINUTE),
  (X'01a2d609f08b717288e87cba8a4c015e',X'01a2d609eeff75d2997188d603b63c32',X'01a2d609eddd7055b5ecd0a6e057dffb',NULL,NULL,'先投实习吧，好几家是按周约面，等你放假刚好去',@seed_time - INTERVAL 324 MINUTE),
  (X'01a2d609f08c72349f2d45fd4e01fac3',X'01a2d609ef0070dcb7bf7c08f316d58c',X'01a2d609edd876888ebb8fe101ee7786',NULL,NULL,'我抽屉还有半张 够吗',@seed_time - INTERVAL 938 MINUTE),
  (X'01a2d609f08d7774b2b70b44605167cc',X'01a2d609ef0070dcb7bf7c08f316d58c',X'01a2d609ede07077b1faed0636794008',X'01a2d609f08c72349f2d45fd4e01fac3',X'01a2d609f08c72349f2d45fd4e01fac3','够了我来拿',@seed_time - INTERVAL 741 MINUTE),
  (X'01a2d609f08f74eaaf22d548fecc36b2',X'01a2d609ef0171a4a1e3183543945b20',X'01a2d609eddf7751813326b68f2ea113',NULL,NULL,'我交了一个表，写了工具、用在哪几节、具体改了一段什么。老师说行',@seed_time - INTERVAL 2678 MINUTE),
  (X'01a2d609f09071a99600b0cc6a63de41',X'01a2d609ef0171a4a1e3183543945b20',X'01a2d609edd27035bd0f9cedfe8713da',X'01a2d609f08f74eaaf22d548fecc36b2',X'01a2d609f08f74eaaf22d548fecc36b2','我们要求另交原稿，看各班要求吧',@seed_time - INTERVAL 2116 MINUTE),
  (X'01a2d609f091740289893af76fb88c20',X'01a2d609ef0171a4a1e3183543945b20',X'01a2d609edd47098aad9111a56a9dbcf',X'01a2d609f09071a99600b0cc6a63de41',X'01a2d609f08f74eaaf22d548fecc36b2','问完了，交前后两个版本，附一页说明',@seed_time - INTERVAL 1671 MINUTE),
  (X'01a2d609f09275f490998909facee940',X'01a2d609ef027542b31e9f57188fb532',X'01a2d609eddd7055b5ecd0a6e057dffb',NULL,NULL,'我有手写的可以吗',@seed_time - INTERVAL 52 MINUTE),
  (X'01a2d609f0937025b1f4a2e09f4c7271',X'01a2d609ef05739fbce521a2aedde80f',X'01a2d609edda7784905a5fc48f0a0f1f',NULL,NULL,'我有个屏幕缺一小段的，借你不要钱',@seed_time - INTERVAL 2263 MINUTE),
  (X'01a2d609f09471f288c6e5aa04d1ba17',X'01a2d609ef05739fbce521a2aedde80f',X'01a2d609edcf755993a4f174eb820003',X'01a2d609f0937025b1f4a2e09f4c7271',X'01a2d609f0937025b1f4a2e09f4c7271','我想了想还是算了哈哈，6和8已经够难分了',@seed_time - INTERVAL 1788 MINUTE),
  (X'01a2d609f09574739cd13bbb1cb41c8f',X'01a2d609ef0677c7897b253fa5204341',X'01a2d609edce714ba7ed95b0ef8a8f91',NULL,NULL,'连着几张都有的那条可以先排掉',@seed_time - INTERVAL 618 MINUTE),
  (X'01a2d609f09674a8854ebf5529d84ae6',X'01a2d609ef07763094f08c467d27f04f',X'01a2d609edcd72a3bdfa8bde4bbb63fa',NULL,NULL,'从我发现有人把体育也算进那个表之后',@seed_time - INTERVAL 199 MINUTE),
  (X'01a2d609f09776c38d2885315cbf1d19',X'01a2d609ef07763094f08c467d27f04f',X'01a2d609eddf7751813326b68f2ea113',NULL,NULL,'开始投简历之后',@seed_time - INTERVAL 157 MINUTE),
  (X'01a2d609f099775aa151f23870761a33',X'01a2d609ef07763094f08c467d27f04f',X'01a2d609edf473a1a418c156204c4aff',X'01a2d609f09776c38d2885315cbf1d19',X'01a2d609f09776c38d2885315cbf1d19','投简历又要填排名了 哎',@seed_time - INTERVAL 124 MINUTE),
  (X'01a2d609f09a777ab6f1e984d5a771ca',X'01a2d609ef0877c89391b1d74a02c5d7',X'01a2d609edeb70b1b5e5a682e61e16bd',NULL,NULL,'把电脑包先放下',@seed_time - INTERVAL 257 MINUTE),
  (X'01a2d609f09b719f9b38d3513d49e74f',X'01a2d609ef097492932bfd6ab9ade53b',X'01a2d609edcc71aeb9ad416de5ad5f67',NULL,NULL,'先问组里，别自己掏钱租，断了要会从中间续',@seed_time - INTERVAL 4171 MINUTE),
  (X'01a2d609f09c744881bbfb547cfe71e9',X'01a2d609ef0b74f4b7f2c27583d7ea40',X'01a2d609edcf755993a4f174eb820003',NULL,NULL,'你俩做的就不是一道题啊',@seed_time - INTERVAL 1401 MINUTE),
  (X'01a2d609f09d755ebf90c680e0b2ddf6',X'01a2d609ef0b74f4b7f2c27583d7ea40',X'01a2d609edda7784905a5fc48f0a0f1f',NULL,NULL,'最好把题目原话发下',@seed_time - INTERVAL 1107 MINUTE),
  (X'01a2d609f09e7134b8f39cdec169c88b',X'01a2d609ef0b74f4b7f2c27583d7ea40',X'01a2d609edd9772b90eadd8dfd74d9fb',X'01a2d609f09d755ebf90c680e0b2ddf6',X'01a2d609f09d755ebf90c680e0b2ddf6','翻到书了，原话是在线段上任取两点，应该按A算',@seed_time - INTERVAL 874 MINUTE),
  (X'01a2d609f09f704b8e80a6414b9ceda7',X'01a2d609ef0d750d804b08b68b9b5359',X'01a2d609edd47098aad9111a56a9dbcf',NULL,NULL,'不要去搜了 我连题目都记串了',@seed_time - INTERVAL 2387 MINUTE),
  (X'01a2d609f0a071d393d74383991b4475',X'01a2d609ef0f75a0bb0cec441a270200',X'01a2d609ede372e6ac944653ff12f19e',NULL,NULL,'试试商场过年临时的，我去年负责给小孩装玩具电池',@seed_time - INTERVAL 1606 MINUTE),
  (X'01a2d609f0a277d5b8f3914d53c768e2',X'01a2d609ef107677bbe0ec7184b927dc',X'01a2d609edce714ba7ed95b0ef8a8f91',NULL,NULL,'记得上面留孔啊',@seed_time - INTERVAL 33 MINUTE),
  (X'01a2d609f0a3732585803654838809b6',X'01a2d609ef107677bbe0ec7184b927dc',X'01a2d609edd673e8a202672e6bb973e3',NULL,NULL,'我要两个！',@seed_time - INTERVAL 16 MINUTE),
  (X'01a2d609f0a470de8420634a5c492923',X'01a2d609ef1173bfb0e9e89d4abd675a',X'01a2d609edeb70b1b5e5a682e61e16bd',NULL,NULL,'哪家',@seed_time - INTERVAL 1755 MINUTE),
  (X'01a2d609f0a5758d97c4722cc9b7e420',X'01a2d609ef1173bfb0e9e89d4abd675a',X'01a2d609eded710888559b5ce85556d8',X'01a2d609f0a470de8420634a5c492923',X'01a2d609f0a470de8420634a5c492923','上次你说炒面太油的那家',@seed_time - INTERVAL 1387 MINUTE),
  (X'01a2d609f0a670e0ac2b35ee17e204c1',X'01a2d609ef12718e921592926d5f0f70',X'01a2d609edd37214b8d062bfb14b5198',NULL,NULL,'第二张，球还在框里',@seed_time - INTERVAL 3500 MINUTE),
  (X'01a2d609f0a776f7af6b44aa922ba12b',X'01a2d609ef1376dda5f366c911781bf7',X'01a2d609edcb772e9ce66bd8403ac105',NULL,NULL,'我上次印社刊那家可以，纸厚点好看',@seed_time - INTERVAL 3775 MINUTE),
  (X'01a2d609f0a87517ab653ef1328ca592',X'01a2d609ef1376dda5f366c911781bf7',X'01a2d609ede4737e980baaafac09c916',X'01a2d609f0a776f7af6b44aa922ba12b',X'01a2d609f0a776f7af6b44aa922ba12b','是西门那家吗',@seed_time - INTERVAL 2983 MINUTE),
  (X'01a2d609f0a97241afb4a64103600067',X'01a2d609ef1376dda5f366c911781bf7',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609f0a87517ab653ef1328ca592',X'01a2d609f0a776f7af6b44aa922ba12b','嗯 白卡我这里还剩一包',@seed_time - INTERVAL 2356 MINUTE),
  (X'01a2d609f0ab71a08ed4af0e17f7cdc9',X'01a2d609ef1573a39a24dffbdbb6bdad',X'01a2d609eddf7751813326b68f2ea113',NULL,NULL,'第三张，字小一点',@seed_time - INTERVAL 5799 MINUTE),
  (X'01a2d609f0ac71d8b93befa23c5265ee',X'01a2d609ef1573a39a24dffbdbb6bdad',X'01a2d609edd47098aad9111a56a9dbcf',NULL,NULL,'第四张像高中语文必修三',@seed_time - INTERVAL 4582 MINUTE),
  (X'01a2d609f0ad708d92cdf2a5c0f0f40e',X'01a2d609ef1670229d68754db1a99a6f',X'01a2d609edd775b38f1747b47a948533',NULL,NULL,'想试试！我车胎有点宽',@seed_time - INTERVAL 1047 MINUTE),
  (X'01a2d609f0ae75ebaa9a5b24455eab8e',X'01a2d609ef18715b8fcc392ea09b994d',X'01a2d609edf376199ccccd14d4d10cb6',NULL,NULL,'先问一句 哪张',@seed_time - INTERVAL 9322 MINUTE),
  (X'01a2d609f0af7683be431c22eb7246ef',X'01a2d609ef18715b8fcc392ea09b994d',X'01a2d609edeb70b1b5e5a682e61e16bd',X'01a2d609f0ae75ebaa9a5b24455eab8e',X'01a2d609f0ae75ebaa9a5b24455eab8e','想放暗涌那张',@seed_time - INTERVAL 7364 MINUTE),
  (X'01a2d609f0b074a3867489742c9f0289',X'01a2d609ef18715b8fcc392ea09b994d',X'01a2d609ede372e6ac944653ff12f19e',X'01a2d609f0af7683be431c22eb7246ef',X'01a2d609f0ae75ebaa9a5b24455eab8e','玩具？有兴趣',@seed_time - INTERVAL 5818 MINUTE),
  (X'01a2d609f0b17713bb5aaf5a87493363',X'01a2d609ef1971658fe40e7236b941e0',X'01a2d609edeb70b1b5e5a682e61e16bd',NULL,NULL,'先把不用的通道静音，来彩排我教你',@seed_time - INTERVAL 2229 MINUTE),
  (X'01a2d609f0b27644b76bf38c2f564800',X'01a2d609ef1a72ebb1a99b0723214ddd',X'01a2d609eddc728083fdc9a8a55948b4',NULL,NULL,'我放宿舍了，回家用老笔记本',@seed_time - INTERVAL 4345 MINUTE),
  (X'01a2d609f0b3747e90222133d2f6efab',X'01a2d609ef1c73799937b0159167a710',X'01a2d609edcc71aeb9ad416de5ad5f67',NULL,NULL,'你是不是开了好几个目录',@seed_time - INTERVAL 456 MINUTE),
  (X'01a2d609f0b473e4bfaabf7eebff45bc',X'01a2d609ef1e730d93e5836b4a13231a',X'01a2d609edcf755993a4f174eb820003',NULL,NULL,'可以啊 我刚好有一筐',@seed_time - INTERVAL 1214 MINUTE),
  (X'01a2d609f0b673aaa12f2b127cd902e5',X'01a2d609ef1f7619a7155349755154e7',X'01a2d609ede372e6ac944653ff12f19e',NULL,NULL,'想要15和16',@seed_time - INTERVAL 3644 MINUTE),
  (X'01a2d609f0b7727aa631dfc1990bd547',X'01a2d609ef21766b88e115288a50dc12',X'01a2d609edd07742bfba8857867d0ebc',NULL,NULL,'能，我上周就买了一枝，老板还给扎了个蝴蝶结',@seed_time - INTERVAL 7217 MINUTE),
  (X'01a2d609f0b8750d8f618a8dd37cada1',X'01a2d609ef227751b54987d3eba162cd',X'01a2d609edd37214b8d062bfb14b5198',NULL,NULL,'你先周末走完一趟紫金山再说',@seed_time - INTERVAL 10178 MINUTE),
  (X'01a2d609f0b977e38065c729932cdb97',X'01a2d609ef227751b54987d3eba162cd',X'01a2d609ede57423bae1b63c8fef1fb5',X'01a2d609f0b8750d8f618a8dd37cada1',X'01a2d609f0b8750d8f618a8dd37cada1','那就先紫金山 有没有一起的',@seed_time - INTERVAL 8041 MINUTE),
  (X'01a2d609f0ba7099a920bba4f2eba10c',X'01a2d609ef2376fbb56f0aca6ea2ac0e',X'01a2d609edd47098aad9111a56a9dbcf',NULL,NULL,'看你当时拍的照片有页眉没',@seed_time - INTERVAL 4163 MINUTE),
  (X'01a2d609f0bb76da95b4325fb6b70945',X'01a2d609ef2472db87e4d55fed5c95e7',X'01a2d609edcc71aeb9ad416de5ad5f67',NULL,NULL,'旧线留着 我想看看',@seed_time - INTERVAL 3601 MINUTE),
  (X'01a2d609f0bc779c8819984e366efe74',X'01a2d609ef25714b843034cd8d252972',X'01a2d609ede2775fb28c6330238e32be',NULL,NULL,'我还会把笑声标上去 有些话笑着说完全是另一个意思',@seed_time - INTERVAL 4862 MINUTE),
  (X'01a2d609f0bd74c9b388085a0f0a3145',X'01a2d609ef267683b76e03171022fe40',X'01a2d609edee72fe9b4d9564a7f6437b',NULL,NULL,'我还有张没贴，给你',@seed_time - INTERVAL 10836 MINUTE),
  (X'01a2d609f0bf7369bdf78af3d9f1d99a',X'01a2d609ef2774a2943d8af03223acef',X'01a2d609eded710888559b5ce85556d8',NULL,NULL,'你俩还是先吃点东西吧',@seed_time - INTERVAL 98 MINUTE),
  (X'01a2d609f0c0702eb955c2ba00197310',X'01a2d609ef2875849c2f55364fe6a024',X'01a2d609eddd7055b5ecd0a6e057dffb',NULL,NULL,'直接问是不是在等你确认入职时间吧',@seed_time - INTERVAL 172 MINUTE),
  (X'01a2d609f0c177c29925d4f3f45e04a4',X'01a2d609ef2b72ed8d0fe42d77635868',X'01a2d609ede2775fb28c6330238e32be',NULL,NULL,'这学期选的艺术实践，每周交，下课要排队给老师看',@seed_time - INTERVAL 7359 MINUTE),
  (X'01a2d609f0c277f1b0dbbacc5329e04f',X'01a2d609ef2d74c6818c57763826834a',X'01a2d609eddf7751813326b68f2ea113',NULL,NULL,'地方志阅览室问过没',@seed_time - INTERVAL 5618 MINUTE),
  (X'01a2d609f0c3748cb88217fb4c45d0ab',X'01a2d609ef2f74f4b8f5fde196ee4662',X'01a2d609edcc71aeb9ad416de5ad5f67',NULL,NULL,'我只让它画图标 箭头自己拉',@seed_time - INTERVAL 3105 MINUTE),
  (X'01a2d609f0c47496946a7fb7f6eb4914',X'01a2d609ef2f74f4b8f5fde196ee4662',X'01a2d609edee72fe9b4d9564a7f6437b',NULL,NULL,'draw.io，后面要改方便点',@seed_time - INTERVAL 2453 MINUTE),
  (X'01a2d609f0c570e9bf595db2bfd5b1b3',X'01a2d609ef3071e693547def5e2d8d74',X'01a2d609ede4737e980baaafac09c916',NULL,NULL,'先试试让背景离花远一点',@seed_time - INTERVAL 9881 MINUTE),
  (X'01a2d609f0c6726a9d4914eabfe8712d',X'01a2d609ef317519825df1280194baa8',X'01a2d609edd47098aad9111a56a9dbcf',NULL,NULL,'买不写日期的，下一次翻开还是昨天',@seed_time - INTERVAL 3895 MINUTE),
  (X'01a2d609f0c77282834bd23fb55e6b04',X'01a2d609ef3570a6882f3e2c65057008',X'01a2d609edd775b38f1747b47a948533',NULL,NULL,'先把那块电源板焊完吧',@seed_time - INTERVAL 4757 MINUTE),
  (X'01a2d609f0c9741cbb58267141a94029',X'01a2d609ef3671628603c78bbd2c7e96',X'01a2d609edd07742bfba8857867d0ebc',NULL,NULL,'直接问同学寒假回家空不空。我上一年住的师姐那间',@seed_time - INTERVAL 728 MINUTE),
  (X'01a2d609f0ca730e94a097b2b6e8abed',X'01a2d609ef377630aa30b659eafb5fda',X'01a2d609edcb772e9ce66bd8403ac105',NULL,NULL,'第一本是精装吗',@seed_time - INTERVAL 1053 MINUTE),
  (X'01a2d609f0cb764b9c7c5c9ce7f66cda',X'01a2d609ef377630aa30b659eafb5fda',X'01a2d609edd47098aad9111a56a9dbcf',X'01a2d609f0ca730e94a097b2b6e8abed',X'01a2d609f0ca730e94a097b2b6e8abed','我回去看看',@seed_time - INTERVAL 832 MINUTE),
  (X'01a2d609f0cc70c6b26072668d91b48c',X'01a2d609ef397446b88eb17e497f5d57',X'01a2d609edd9772b90eadd8dfd74d9fb',NULL,NULL,'别抄会的，尤其是那种你闭着眼都会写的定义',@seed_time - INTERVAL 562 MINUTE),
  (X'01a2d609f0cd74e38f970fa5e675726e',X'01a2d609ef397446b88eb17e497f5d57',X'01a2d609edcf755993a4f174eb820003',NULL,NULL,'我一般抄一道自己错过好几次的例题',@seed_time - INTERVAL 444 MINUTE),
  (X'01a2d609f0ce73e4b2d9e9c006eaa87c',X'01a2d609ef397446b88eb17e497f5d57',X'01a2d609edda7784905a5fc48f0a0f1f',X'01a2d609f0cd74e38f970fa5e675726e',X'01a2d609f0cd74e38f970fa5e675726e','试了，发现光这类题就能写三张',@seed_time - INTERVAL 351 MINUTE),
  (X'01a2d609f0cf7567956473eecc4f0752',X'01a2d609ef3c76038fddc4a1873cd0d2',X'01a2d609eddf7751813326b68f2ea113',NULL,NULL,'我现在先去图书馆搜，搜完把 PDF 扔回去让它找原句',@seed_time - INTERVAL 165 MINUTE),
  (X'01a2d609f0d0734d9ff513f194a5333c',X'01a2d609ef3c76038fddc4a1873cd0d2',X'01a2d609edcb772e9ce66bd8403ac105',NULL,NULL,'它上次给我编了个译者 我还查了半小时人家生平',@seed_time - INTERVAL 130 MINUTE),
  (X'01a2d609f0d273c79769249e4a071f92',X'01a2d609ef3d76daa6f354d940f4a240',X'01a2d609edd27035bd0f9cedfe8713da',NULL,NULL,'收了 感谢',@seed_time - INTERVAL 93 MINUTE),
  (X'01a2d609f0d370d8a2268f5d27bf6947',X'01a2d609ef3e733ba0befc48c41e3eef',X'01a2d609edd876888ebb8fe101ee7786',NULL,NULL,'先把你那份PDF导出来看看多大吧 我上次传了二十分钟',@seed_time - INTERVAL 1870 MINUTE),
  (X'01a2d609f0d473e09afe3ce7f2e3aa0d',X'01a2d609ef4177c58e971cf4e01f49ec',X'01a2d609ede172f2b802a75a384c9b3d',NULL,NULL,'我们只要两个小圆片能塞下不',@seed_time - INTERVAL 3632 MINUTE),
  (X'01a2d609f0d57388972f4d2b6c8cdbd5',X'01a2d609ef4177c58e971cf4e01f49ec',X'01a2d609edd775b38f1747b47a948533',X'01a2d609f0d473e09afe3ce7f2e3aa0d',X'01a2d609f0d473e09afe3ce7f2e3aa0d','可以，尺寸给一下',@seed_time - INTERVAL 2870 MINUTE),
  (X'01a2d609f0d674959e9abb6a976076d7',X'01a2d609ef4273baba405492900ef6b2',X'01a2d609eddd7055b5ecd0a6e057dffb',NULL,NULL,'我这边仙林一直是仙灵',@seed_time - INTERVAL 638 MINUTE),
  (X'01a2d609f0d77741a6347fa36530d413',X'01a2d609ef4371aa80e55740d2533669',X'01a2d609edef74eebf5c21c15f13b228',NULL,NULL,'我也英语一，你想说的话我听',@seed_time - INTERVAL 3082 MINUTE),
  (X'01a2d609f0d87189a6c914dc4bb01227',X'01a2d609ef4477cd99daae4da4231c5b',X'01a2d609edf376199ccccd14d4d10cb6',NULL,NULL,'收，周二排练的时候带来行吗',@seed_time - INTERVAL 2621 MINUTE),
  (X'01a2d609f0d97063b66bae578b228699',X'01a2d609ef45715b93a0fc26cb89abd7',X'01a2d609ede4737e980baaafac09c916',NULL,NULL,'我周五只看见了小䴙䴘，不过潜水也好玩',@seed_time - INTERVAL 449 MINUTE);

INSERT INTO replies(id,post_id,author_id,parent_reply_id,root_reply_id,content,created_at) VALUES
  (X'01a2d609efae7487b0a16146e622c575',X'01a2d609ef47739b84a81d2d1cd2a302',X'01a2d609edcf755993a4f174eb820003',NULL,NULL,'我有俩，一把手胶掉渣一把线松了 你挑吧',@seed_time - INTERVAL 514 MINUTE),
  (X'01a2d609efaf7399adb963a8fe4a35d2',X'01a2d609ef47739b84a81d2d1cd2a302',X'01a2d609edd9772b90eadd8dfd74d9fb',NULL,NULL,'先别买啊，我们第一节课老师推了一车拍出来',@seed_time - INTERVAL 473 MINUTE),
  (X'01a2d609efb0710eac5997845facd788',X'01a2d609ef47739b84a81d2d1cd2a302',X'01a2d609ede9701b9b59c44370d19158',X'01a2d609efaf7399adb963a8fe4a35d2',X'01a2d609efaf7399adb963a8fe4a35d2','好！那我先去上一次看看',@seed_time - INTERVAL 421 MINUTE),
  (X'01a2d609efb176b18ee013abe5951339',X'01a2d609ef4974a099f4ca5456c5e0c9',X'01a2d609edcc71aeb9ad416de5ad5f67',NULL,NULL,'先把I-JEPA过一遍吧',@seed_time - INTERVAL 170 MINUTE),
  (X'01a2d609efb27445900b33ad4696f5af',X'01a2d609ef4974a099f4ca5456c5e0c9',X'01a2d609edf771faa10fda5c8cf474ff',NULL,NULL,'啊？前几天就看到有人跑了',@seed_time - INTERVAL 161 MINUTE),
  (X'01a2d609efb3747986d1034fb4fac003',X'01a2d609ef4974a099f4ca5456c5e0c9',X'01a2d609edee72fe9b4d9564a7f6437b',X'01a2d609efb27445900b33ad4696f5af',X'01a2d609efb27445900b33ad4696f5af','有个是别人复现的',@seed_time - INTERVAL 155 MINUTE),
  (X'01a2d609efb4735cb73ba5ec129082a3',X'01a2d609ef4974a099f4ca5456c5e0c9',X'01a2d609eddc728083fdc9a8a55948b4',X'01a2d609efb176b18ee013abe5951339',X'01a2d609efb176b18ee013abe5951339','嗯嗯在看了，图3里那几个框是每次随机选还是有固定位置的？',@seed_time - INTERVAL 145 MINUTE),
  (X'01a2d609efb570589043574bbb50078a',X'01a2d609ef4974a099f4ca5456c5e0c9',X'01a2d609edd9772b90eadd8dfd74d9fb',NULL,NULL,'这就是那个I’ve solved JEPA吗',@seed_time - INTERVAL 121 MINUTE),
  (X'01a2d609efb773a0a83365db6302a0a8',X'01a2d609ef4974a099f4ca5456c5e0c9',X'01a2d609edec74b9bb90068f7afd5af8',X'01a2d609efb570589043574bbb50078a',X'01a2d609efb570589043574bbb50078a','对',@seed_time - INTERVAL 110 MINUTE),
  (X'01a2d609efb871039921777adb490d0b',X'01a2d609ef4974a099f4ca5456c5e0c9',X'01a2d609edf771faa10fda5c8cf474ff',X'01a2d609efb3747986d1034fb4fac003',X'01a2d609efb27445900b33ad4696f5af','我去看了眼还真是，之前收藏的那个不是这个',@seed_time - INTERVAL 72 MINUTE),
  (X'01a2d609efb97152aaebe0b1a48d2f35',X'01a2d609ef4974a099f4ca5456c5e0c9',X'01a2d609eddc728083fdc9a8a55948b4',NULL,NULL,'有群的话拉我下谢谢',@seed_time - INTERVAL 63 MINUTE),
  (X'01a2d609efba7070b821e06d44d34baa',X'01a2d609ef4b7288a45f592e917938de',X'01a2d609ede07077b1faed0636794008',NULL,NULL,'能竖吗',@seed_time - INTERVAL 60 MINUTE),
  (X'01a2d609efbb713b866d19e236297aaf',X'01a2d609ef4b7288a45f592e917938de',X'01a2d609edcd72a3bdfa8bde4bbb63fa',X'01a2d609efba7070b821e06d44d34baa',X'01a2d609efba7070b821e06d44d34baa','原装底座不行，后面有四个螺丝孔',@seed_time - INTERVAL 58 MINUTE),
  (X'01a2d609efbc74b0bd83a11d87e981cb',X'01a2d609ef4b7288a45f592e917938de',X'01a2d609edf17634a70e0189c7d72b6c',NULL,NULL,'还有吗 160的话晚饭前能拿',@seed_time - INTERVAL 52 MINUTE),
  (X'01a2d609efbd7127b92aa8404612e41d',X'01a2d609ef4b7288a45f592e917938de',X'01a2d609edcd72a3bdfa8bde4bbb63fa',X'01a2d609efbc74b0bd83a11d87e981cb',X'01a2d609efbc74b0bd83a11d87e981cb','看下私信',@seed_time - INTERVAL 46 MINUTE),
  (X'01a2d609efbe763d9af85dbca38b79cf',X'01a2d609ef4b7288a45f592e917938de',X'01a2d609edd577429fc65b0d484354fd',NULL,NULL,'排一个，楼上鸽了喊我',@seed_time - INTERVAL 28 MINUTE),
  (X'01a2d609efc0714191c7b19343116868',X'01a2d609ef4b7288a45f592e917938de',X'01a2d609edcd72a3bdfa8bde4bbb63fa',X'01a2d609efbe763d9af85dbca38b79cf',X'01a2d609efbe763d9af85dbca38b79cf','暂定了，出了我改标题',@seed_time - INTERVAL 15 MINUTE),
  (X'01a2d609efc175e5bbef3766cf640194',X'01a2d609ef4c755ea00f6190a8bb471a',X'01a2d609edd775b38f1747b47a948533',NULL,NULL,'我们导也在',@seed_time - INTERVAL 276 MINUTE),
  (X'01a2d609efc2760bb067b27e9eecae73',X'01a2d609ef4c755ea00f6190a8bb471a',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609efc175e5bbef3766cf640194',X'01a2d609efc175e5bbef3766cf640194','真的假的',@seed_time - INTERVAL 172 MINUTE),
  (X'01a2d609efc375069fd4b865d6869df0',X'01a2d609ef4c755ea00f6190a8bb471a',X'01a2d609edd775b38f1747b47a948533',X'01a2d609efc2760bb067b27e9eecae73',X'01a2d609efc175e5bbef3766cf640194','他说他在 我也没见到截图啊',@seed_time - INTERVAL 146 MINUTE),
  (X'01a2d609efc47061b71211e6d4604fc2',X'01a2d609ef4c755ea00f6190a8bb471a',X'01a2d609edcd72a3bdfa8bde4bbb63fa',NULL,NULL,'从头到尾只看过那几张长图',@seed_time - INTERVAL 101 MINUTE),
  (X'01a2d609efc574a381c6b062daef2576',X'01a2d609ef4c755ea00f6190a8bb471a',X'01a2d609edee72fe9b4d9564a7f6437b',NULL,NULL,'有人有全的吗',@seed_time - INTERVAL 59 MINUTE),
  (X'01a2d609efc676d3bb5a50b8028adb74',X'01a2d609ef4c755ea00f6190a8bb471a',X'01a2d609ede172f2b802a75a384c9b3d',X'01a2d609efc574a381c6b062daef2576',X'01a2d609efc574a381c6b062daef2576','同求，别发压缩过的，放大了全是糊的',@seed_time - INTERVAL 58 MINUTE),
  (X'01a2d609efc77493aeba8774832ef2c2',X'01a2d609ef4d764f9f2e61cae3440fc0',X'01a2d609edf875259dce5b1329ccd116',NULL,NULL,'蹲蹲 我今天也要看完概统',@seed_time - INTERVAL 764 MINUTE),
  (X'01a2d609efc876a9b17332211ad47a39',X'01a2d609ef4d764f9f2e61cae3440fc0',X'01a2d609ede2775fb28c6330238e32be',NULL,NULL,'先去吃饭了',@seed_time - INTERVAL 615 MINUTE),
  (X'01a2d609efca7765957dd66940f24a49',X'01a2d609ef4d764f9f2e61cae3440fc0',X'01a2d609edf875259dce5b1329ccd116',X'01a2d609efc876a9b17332211ad47a39',X'01a2d609efc876a9b17332211ad47a39','姐妹看完没',@seed_time - INTERVAL 560 MINUTE),
  (X'01a2d609efcb7649a9a3001864072ee1',X'01a2d609ef4e73fb9e213e6ddd694149',X'01a2d609edf275dfb36a93820924b262',NULL,NULL,'我7点08的 赶得上不',@seed_time - INTERVAL 130 MINUTE),
  (X'01a2d609efcc74808544cc95a65fc405',X'01a2d609ef4e73fb9e213e6ddd694149',X'01a2d609edec74b9bb90068f7afd5af8',X'01a2d609efcb7649a9a3001864072ee1',X'01a2d609efcb7649a9a3001864072ee1','你这个有点悬，我们最早那班七点五十',@seed_time - INTERVAL 119 MINUTE),
  (X'01a2d609efcd721aa41fe015c24231ae',X'01a2d609ef4e73fb9e213e6ddd694149',X'01a2d609edf771faa10fda5c8cf474ff',NULL,NULL,'8:13 就一个书包',@seed_time - INTERVAL 87 MINUTE),
  (X'01a2d609efce73e89c563c3fdcac2fbb',X'01a2d609ef4e73fb9e213e6ddd694149',X'01a2d609edec74b9bb90068f7afd5af8',X'01a2d609efcd721aa41fe015c24231ae',X'01a2d609efcd721aa41fe015c24231ae','私了',@seed_time - INTERVAL 78 MINUTE),
  (X'01a2d609efcf73d1835ed8be8dc962ef',X'01a2d609ef4f75a980d4f78fef899445',X'01a2d609edd577429fc65b0d484354fd',NULL,NULL,'往珠江路走几步有家卖小碗菜的',@seed_time - INTERVAL 150 MINUTE),
  (X'01a2d609efd077a38de2bf1b0a580925',X'01a2d609ef4f75a980d4f78fef899445',X'01a2d609edd876888ebb8fe101ee7786',NULL,NULL,'南园门口烤鸭饭我可以连吃三天',@seed_time - INTERVAL 135 MINUTE),
  (X'01a2d609efd1747eae5c043972e86882',X'01a2d609ef4f75a980d4f78fef899445',X'01a2d609edd07742bfba8857867d0ebc',X'01a2d609efd077a38de2bf1b0a580925',X'01a2d609efd077a38de2bf1b0a580925','烤鸭饭已经是我上周的全部晚饭了',@seed_time - INTERVAL 127 MINUTE),
  (X'01a2d609efd37493aecfa24bcfa17727',X'01a2d609ef4f75a980d4f78fef899445',X'01a2d609edcd72a3bdfa8bde4bbb63fa',NULL,NULL,'我也一个人，要不拼两个菜？',@seed_time - INTERVAL 71 MINUTE),
  (X'01a2d609efd47760a5a30d2c0925dfec',X'01a2d609ef4f75a980d4f78fef899445',X'01a2d609edd07742bfba8857867d0ebc',X'01a2d609efd37493aecfa24bcfa17727',X'01a2d609efd37493aecfa24bcfa17727','可以！周四我不值班',@seed_time - INTERVAL 44 MINUTE),
  (X'01a2d609efd570ccad6a8f16cb48a66e',X'01a2d609ef50711f9f76a1524929d1e9',X'01a2d609edd775b38f1747b47a948533',NULL,NULL,'有个捷安特老款，篮子有点歪，锁钥匙只剩一把',@seed_time - INTERVAL 196 MINUTE),
  (X'01a2d609efd6733091d52609a56d13ae',X'01a2d609ef50711f9f76a1524929d1e9',X'01a2d609edd37214b8d062bfb14b5198',X'01a2d609efd570ccad6a8f16cb48a66e',X'01a2d609efd570ccad6a8f16cb48a66e','多少出',@seed_time - INTERVAL 191 MINUTE),
  (X'01a2d609efd771bc90993aa36fa869f2',X'01a2d609ef50711f9f76a1524929d1e9',X'01a2d609edd775b38f1747b47a948533',X'01a2d609efd6733091d52609a56d13ae',X'01a2d609efd570ccad6a8f16cb48a66e','120，后胎刚补的',@seed_time - INTERVAL 179 MINUTE),
  (X'01a2d609efd873579c70f80d9f60d5b3',X'01a2d609ef50711f9f76a1524929d1e9',X'01a2d609edcf755993a4f174eb820003',NULL,NULL,'那个车筐你还要么',@seed_time - INTERVAL 164 MINUTE),
  (X'01a2d609efd97625b54e0a30969f275b',X'01a2d609ef50711f9f76a1524929d1e9',X'01a2d609edd37214b8d062bfb14b5198',X'01a2d609efd873579c70f80d9f60d5b3',X'01a2d609efd873579c70f80d9f60d5b3','给我留一下！等试了车再来',@seed_time - INTERVAL 141 MINUTE),
  (X'01a2d609efdb740faa035f04325aaa32',X'01a2d609ef52721997ce7ff36e50227a',X'01a2d609ede4737e980baaafac09c916',NULL,NULL,'拿图找点，找不到就跟着前面的人跑',@seed_time - INTERVAL 210 MINUTE),
  (X'01a2d609efdc71f6b78f4b55fae02d32',X'01a2d609ef52721997ce7ff36e50227a',X'01a2d609edde715a9a8ade6de8934529',X'01a2d609efdb740faa035f04325aaa32',X'01a2d609efdb740faa035f04325aaa32','别 我们上次跟着一个夜跑的大哥跑出去了',@seed_time - INTERVAL 196 MINUTE),
  (X'01a2d609efdd75c08ca3c6176bfa2068',X'01a2d609ef52721997ce7ff36e50227a',X'01a2d609edf875259dce5b1329ccd116',X'01a2d609efdc71f6b78f4b55fae02d32',X'01a2d609efdb740faa035f04325aaa32','笑死',@seed_time - INTERVAL 190 MINUTE),
  (X'01a2d609efde74279476b7a17f1e7eac',X'01a2d609ef52721997ce7ff36e50227a',X'01a2d609edd9772b90eadd8dfd74d9fb',NULL,NULL,'不同人点位顺序不一定一样，跟我选网球吧 一学期都在捡球',@seed_time - INTERVAL 166 MINUTE),
  (X'01a2d609efdf7047be0af957575ca180',X'01a2d609ef52721997ce7ff36e50227a',X'01a2d609ede7775a809cbb9ad71a9956',X'01a2d609efde74279476b7a17f1e7eac',X'01a2d609efde74279476b7a17f1e7eac','网球没抽中😇',@seed_time - INTERVAL 130 MINUTE),
  (X'01a2d609efe07337906eb09b691df3cd',X'01a2d609ef5370ce88aa7e11ba670b17',X'01a2d609edce714ba7ed95b0ef8a8f91',NULL,NULL,'你怎么不换个轮子',@seed_time - INTERVAL 318 MINUTE),
  (X'01a2d609efe17410ae37059df301e774',X'01a2d609ef5370ce88aa7e11ba670b17',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609efe07337906eb09b691df3cd',X'01a2d609efe07337906eb09b691df3cd','轮子把下面一块塑料也带走了😭',@seed_time - INTERVAL 314 MINUTE),
  (X'01a2d609efe273e3b64303e1dd2b16a7',X'01a2d609ef5370ce88aa7e11ba670b17',X'01a2d609edd47098aad9111a56a9dbcf',NULL,NULL,'有个薄荷绿的 50，拉杆第二档有时候卡，要的话我下课推出来',@seed_time - INTERVAL 300 MINUTE),
  (X'01a2d609efe47733b2f1606980ff9aec',X'01a2d609ef5370ce88aa7e11ba670b17',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609efe273e3b64303e1dd2b16a7',X'01a2d609efe273e3b64303e1dd2b16a7','可！看私信',@seed_time - INTERVAL 298 MINUTE),
  (X'01a2d609efe572638de2d6a293f63e07',X'01a2d609ef5370ce88aa7e11ba670b17',X'01a2d609edd673e8a202672e6bb973e3',NULL,NULL,'你借来拖箱子的露营车还要续吗',@seed_time - INTERVAL 260 MINUTE),
  (X'01a2d609efe675b6be3597c4ace782b3',X'01a2d609ef5370ce88aa7e11ba670b17',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609efe572638de2d6a293f63e07',X'01a2d609efe572638de2d6a293f63e07','不用啦，已经有人接了',@seed_time - INTERVAL 234 MINUTE),
  (X'01a2d609efe772be8ba442abd85404d1',X'01a2d609ef5477479c6a37bd16c02cf8',X'01a2d609edf670b0a1d3d88cfbae1303',NULL,NULL,'啊啊是弹小情歌那个吗',@seed_time - INTERVAL 328 MINUTE),
  (X'01a2d609efe873ff98f7762923b9b617',X'01a2d609ef5477479c6a37bd16c02cf8',X'01a2d609edd27035bd0f9cedfe8713da',X'01a2d609efe772be8ba442abd85404d1',X'01a2d609efe772be8ba442abd85404d1','对的！',@seed_time - INTERVAL 312 MINUTE),
  (X'01a2d609efe9748fab6811a6315a3d75',X'01a2d609ef5477479c6a37bd16c02cf8',X'01a2d609edeb70b1b5e5a682e61e16bd',NULL,NULL,'想起我第一次街演，台下唯一的观众是等外卖的',@seed_time - INTERVAL 261 MINUTE),
  (X'01a2d609efea77fa9c26eee019cd3b79',X'01a2d609ef5477479c6a37bd16c02cf8',X'01a2d609edf376199ccccd14d4d10cb6',X'01a2d609efe9748fab6811a6315a3d75',X'01a2d609efe9748fab6811a6315a3d75','他听了多久',@seed_time - INTERVAL 189 MINUTE),
  (X'01a2d609efeb74b7a26242cc9f3fac05',X'01a2d609ef5477479c6a37bd16c02cf8',X'01a2d609edeb70b1b5e5a682e61e16bd',X'01a2d609efea77fa9c26eee019cd3b79',X'01a2d609efe9748fab6811a6315a3d75','一首半，外卖到了他还听到副歌结束再走的',@seed_time - INTERVAL 133 MINUTE),
  (X'01a2d609efed77a89049fda36b019194',X'01a2d609ef5575329203500a636c10a7',X'01a2d609edec74b9bb90068f7afd5af8',NULL,NULL,'我补胎包里好像有',@seed_time - INTERVAL 88 MINUTE),
  (X'01a2d609efee747eb3f565561c0cd569',X'01a2d609ef5575329203500a636c10a7',X'01a2d609edee72fe9b4d9564a7f6437b',X'01a2d609efed77a89049fda36b019194',X'01a2d609efed77a89049fda36b019194','下楼了',@seed_time - INTERVAL 81 MINUTE),
  (X'01a2d609efef72adabffb7e9b5f7b5b5',X'01a2d609ef567685991bfe037dbf74ef',X'01a2d609ede87490993ae3633227b7a7',NULL,NULL,'邮件标题是不是 感谢你对我们的关注',@seed_time - INTERVAL 427 MINUTE),
  (X'01a2d609eff07452a01c6927833bb248',X'01a2d609ef567685991bfe037dbf74ef',X'01a2d609edea75ea99bd3cbe86dec8e0',X'01a2d609efef72adabffb7e9b5f7b5b5',X'01a2d609efef72adabffb7e9b5f7b5b5','哈哈一字不差',@seed_time - INTERVAL 400 MINUTE),
  (X'01a2d609eff171989d13f894cea396bd',X'01a2d609ef567685991bfe037dbf74ef',X'01a2d609edcd72a3bdfa8bde4bbb63fa',NULL,NULL,'我暑假面的那个昨天才发，现在都冬天了',@seed_time - INTERVAL 354 MINUTE),
  (X'01a2d609eff2760392cbee8fae349444',X'01a2d609ef567685991bfe037dbf74ef',X'01a2d609eddd7055b5ecd0a6e057dffb',NULL,NULL,'抱一下，可以互看简历，我投的是用研',@seed_time - INTERVAL 214 MINUTE),
  (X'01a2d609eff377e698d2bb9b4c6be241',X'01a2d609ef57704a8aa80c7791e665a5',X'01a2d609edf376199ccccd14d4d10cb6',NULL,NULL,'有谱吗 可以试试',@seed_time - INTERVAL 465 MINUTE),
  (X'01a2d609eff47053819870cfa6eb709b',X'01a2d609ef57704a8aa80c7791e665a5',X'01a2d609edeb70b1b5e5a682e61e16bd',X'01a2d609eff377e698d2bb9b4c6be241',X'01a2d609eff377e698d2bb9b4c6be241','有！降了全音，原调唱不上去',@seed_time - INTERVAL 450 MINUTE),
  (X'01a2d609eff5729fa4229c6ad9536cfd',X'01a2d609ef57704a8aa80c7791e665a5',X'01a2d609edfa73ecb882137118107238',NULL,NULL,'想听',@seed_time - INTERVAL 439 MINUTE),
  (X'01a2d609eff774929312408704a3a93e',X'01a2d609ef57704a8aa80c7791e665a5',X'01a2d609eded710888559b5ce85556d8',NULL,NULL,'我能来拍吗',@seed_time - INTERVAL 212 MINUTE),
  (X'01a2d609eff871d78c9915efb089e43b',X'01a2d609ef57704a8aa80c7791e665a5',X'01a2d609edeb70b1b5e5a682e61e16bd',X'01a2d609eff774929312408704a3a93e',X'01a2d609eff774929312408704a3a93e','来，给你留个不挡镜头的位置',@seed_time - INTERVAL 140 MINUTE),
  (X'01a2d609eff977669ca951a9e2996f27',X'01a2d609ef587584b7781fb635584b09',X'01a2d609edde715a9a8ade6de8934529',NULL,NULL,'化学楼侧门蓝车车把上挂了一只，快去看看',@seed_time - INTERVAL 493 MINUTE),
  (X'01a2d609effa767a9b3d319233f0a2e8',X'01a2d609ef587584b7781fb635584b09',X'01a2d609edda7784905a5fc48f0a0f1f',X'01a2d609eff977669ca951a9e2996f27',X'01a2d609eff977669ca951a9e2996f27','是我的！！谢谢你',@seed_time - INTERVAL 482 MINUTE),
  (X'01a2d609effb72f2a4118d27ae73cad7',X'01a2d609ef597724a032ae5df314c3b3',X'01a2d609edd47098aad9111a56a9dbcf',NULL,NULL,'要',@seed_time - INTERVAL 568 MINUTE),
  (X'01a2d609effc74f78e75cb6d965360cd',X'01a2d609ef597724a032ae5df314c3b3',X'01a2d609edef74eebf5c21c15f13b228',NULL,NULL,'看到最后一句突然有点想哭',@seed_time - INTERVAL 532 MINUTE),
  (X'01a2d609effe770a90ec2ab3d340950a',X'01a2d609ef597724a032ae5df314c3b3',X'01a2d609eddf7751813326b68f2ea113',X'01a2d609effc74f78e75cb6d965360cd',X'01a2d609effc74f78e75cb6d965360cd','我当时也是，端着盘子坐了半天',@seed_time - INTERVAL 491 MINUTE),
  (X'01a2d609efff7490a1dcea7331349912',X'01a2d609ef597724a032ae5df314c3b3',X'01a2d609ede2775fb28c6330238e32be',NULL,NULL,'那答完就先歇会儿吧',@seed_time - INTERVAL 388 MINUTE),
  (X'01a2d609f00076918e397777c67da937',X'01a2d609ef5a750485370b0c1b5953cd',X'01a2d609eddc728083fdc9a8a55948b4',NULL,NULL,'线我要！',@seed_time - INTERVAL 613 MINUTE),
  (X'01a2d609f001772db4aad22dafde121d',X'01a2d609ef5a750485370b0c1b5953cd',X'01a2d609ede172f2b802a75a384c9b3d',NULL,NULL,'排线',@seed_time - INTERVAL 608 MINUTE),
  (X'01a2d609f002768f96fb48fae7d5eef0',X'01a2d609ef5a750485370b0c1b5953cd',X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609f00076918e397777c67da937',X'01a2d609f00076918e397777c67da937','下课带过来给你，支架有人要不',@seed_time - INTERVAL 586 MINUTE),
  (X'01a2d609f003767dab2fabcc4ffbb84c',X'01a2d609ef5a750485370b0c1b5953cd',X'01a2d609edd775b38f1747b47a948533',NULL,NULL,'支架10收',@seed_time - INTERVAL 412 MINUTE),
  (X'01a2d609f004758cbf7a9e6b2bacfb69',X'01a2d609ef5a750485370b0c1b5953cd',X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609f003767dab2fabcc4ffbb84c',X'01a2d609f003767dab2fabcc4ffbb84c','你先把我那把尖嘴钳还了',@seed_time - INTERVAL 362 MINUTE),
  (X'01a2d609f0057117b9e678b5046282f2',X'01a2d609ef5c75f8b5cd94cb108e3b30',X'01a2d609edcd72a3bdfa8bde4bbb63fa',NULL,NULL,'有纸箱没，可以问水果店要一个',@seed_time - INTERVAL 810 MINUTE),
  (X'01a2d609f00671f19a2bb8a401de8841',X'01a2d609ef5c75f8b5cd94cb108e3b30',X'01a2d609edf17634a70e0189c7d72b6c',NULL,NULL,'我手里有个露营车 你什么时候用',@seed_time - INTERVAL 770 MINUTE),
  (X'01a2d609f007720092361017309e2d69',X'01a2d609ef5c75f8b5cd94cb108e3b30',X'01a2d609ede07077b1faed0636794008',X'01a2d609f00671f19a2bb8a401de8841',X'01a2d609f00671f19a2bb8a401de8841','今晚来得及吗 私你了',@seed_time - INTERVAL 739 MINUTE),
  (X'01a2d609f00976e38a998095412d7686',X'01a2d609ef5e76ec811b954afc55d525',X'01a2d609edde715a9a8ade6de8934529',NULL,NULL,'前面那只我也见过',@seed_time - INTERVAL 7 MINUTE),
  (X'01a2d609f00a774c86eb54af2a666fbd',X'01a2d609ef5e76ec811b954afc55d525',X'01a2d609edef74eebf5c21c15f13b228',NULL,NULL,'我只见过第二只',@seed_time - INTERVAL 4 MINUTE),
  (X'01a2d609f00b76ba8b701994375de7df',X'01a2d609ef5e76ec811b954afc55d525',X'01a2d609edd37214b8d062bfb14b5198',NULL,NULL,'不止，还有一只短尾巴的',@seed_time - INTERVAL 2 MINUTE),
  (X'01a2d609f00c744394299059e384eac6',X'01a2d609ef5f75cda0b45b02812ffd1c',X'01a2d609edcd72a3bdfa8bde4bbb63fa',NULL,NULL,'我也发了个六点半的，能合一起吗',@seed_time - INTERVAL 260 MINUTE),
  (X'01a2d609f00d70dda673bde772d2365a',X'01a2d609ef5f75cda0b45b02812ffd1c',X'01a2d609edd577429fc65b0d484354fd',X'01a2d609f00c744394299059e384eac6',X'01a2d609f00c744394299059e384eac6','你几个人？',@seed_time - INTERVAL 247 MINUTE),
  (X'01a2d609f00e71458c64f769e546c51b',X'01a2d609ef5f75cda0b45b02812ffd1c',X'01a2d609edcd72a3bdfa8bde4bbb63fa',X'01a2d609f00d70dda673bde772d2365a',X'01a2d609f00c744394299059e384eac6','目前只有我哈哈哈',@seed_time - INTERVAL 233 MINUTE),
  (X'01a2d609f00f75418184de47b3cb7e21',X'01a2d609ef5f75cda0b45b02812ffd1c',X'01a2d609edd577429fc65b0d484354fd',X'01a2d609f00e71458c64f769e546c51b',X'01a2d609f00c744394299059e384eac6','那正好 私',@seed_time - INTERVAL 209 MINUTE),
  (X'01a2d609f01076e69d7fc5f5b07b989a',X'01a2d609ef60716a818cebf21334a1c6',X'01a2d609edcc71aeb9ad416de5ad5f67',NULL,NULL,'训练集有增强没',@seed_time - INTERVAL 1239 MINUTE),
  (X'01a2d609f01172aa847afad0e42cb68b',X'01a2d609ef60716a818cebf21334a1c6',X'01a2d609eddc728083fdc9a8a55948b4',X'01a2d609f01076e69d7fc5f5b07b989a',X'01a2d609f01076e69d7fc5f5b07b989a','有随机裁剪和翻转',@seed_time - INTERVAL 1232 MINUTE),
  (X'01a2d609f01373c28de899b8e6128391',X'01a2d609ef60716a818cebf21334a1c6',X'01a2d609ede172f2b802a75a384c9b3d',X'01a2d609f01172aa847afad0e42cb68b',X'01a2d609f01076e69d7fc5f5b07b989a','那你把训练集也走一遍验证的流程测一下？记得eval',@seed_time - INTERVAL 1202 MINUTE),
  (X'01a2d609f0147021b46d85b3be54693c',X'01a2d609ef60716a818cebf21334a1c6',X'01a2d609eddc728083fdc9a8a55948b4',X'01a2d609f01373c28de899b8e6128391',X'01a2d609f01076e69d7fc5f5b07b989a','破案了 还有个随机擦除忘了关',@seed_time - INTERVAL 633 MINUTE),
  (X'01a2d609f01577d0ae352b1720213498',X'01a2d609ef6177659b0a48ac929db900',X'01a2d609edd27035bd0f9cedfe8713da',NULL,NULL,'在南京听到方言真的会忍不住回头',@seed_time - INTERVAL 1186 MINUTE),
  (X'01a2d609f016739c9d1d0006d7ccde96',X'01a2d609ef6177659b0a48ac929db900',X'01a2d609edd47098aad9111a56a9dbcf',NULL,NULL,'我在食堂遇到一个，说着说着发现我俩高中隔壁班的',@seed_time - INTERVAL 957 MINUTE),
  (X'01a2d609f01776129bbda1b5e60fb2eb',X'01a2d609ef62709695e282425c3beb5a',X'01a2d609edd775b38f1747b47a948533',NULL,NULL,'几楼',@seed_time - INTERVAL 1478 MINUTE),
  (X'01a2d609f01871f296833ba25bc7b23e',X'01a2d609ef62709695e282425c3beb5a',X'01a2d609edcf755993a4f174eb820003',X'01a2d609f01776129bbda1b5e60fb2eb',X'01a2d609f01776129bbda1b5e60fb2eb','六',@seed_time - INTERVAL 1471 MINUTE),
  (X'01a2d609f01975f7bb468fbe609bf13e',X'01a2d609ef62709695e282425c3beb5a',X'01a2d609edd775b38f1747b47a948533',X'01a2d609f01871f296833ba25bc7b23e',X'01a2d609f01776129bbda1b5e60fb2eb','告辞',@seed_time - INTERVAL 1464 MINUTE),
  (X'01a2d609f01b743e97fbbf4a7444a9ab',X'01a2d609ef62709695e282425c3beb5a',X'01a2d609edd37214b8d062bfb14b5198',NULL,NULL,'我要，喊了我室友一起',@seed_time - INTERVAL 1431 MINUTE),
  (X'01a2d609f01c72d08cccd6c8d1d205b4',X'01a2d609ef637027b44b75ab5847418a',X'01a2d609edd07742bfba8857867d0ebc',NULL,NULL,'我能分四个',@seed_time - INTERVAL 1577 MINUTE),
  (X'01a2d609f01d70b19fe850bb134f5049',X'01a2d609ef637027b44b75ab5847418a',X'01a2d609edd876888ebb8fe101ee7786',NULL,NULL,'+4',@seed_time - INTERVAL 1553 MINUTE),
  (X'01a2d609f01e7271baab6ca90a12777d',X'01a2d609ef637027b44b75ab5847418a',X'01a2d609edcd72a3bdfa8bde4bbb63fa',NULL,NULL,'还剩几个我包了',@seed_time - INTERVAL 1549 MINUTE),
  (X'01a2d609f01f74d09d89e68dc68ff058',X'01a2d609ef637027b44b75ab5847418a',X'01a2d609ede372e6ac944653ff12f19e',X'01a2d609f01e7271baab6ca90a12777d',X'01a2d609f01e7271baab6ca90a12777d','好！到了一起下楼',@seed_time - INTERVAL 1502 MINUTE),
  (X'01a2d609f02072ea8ac7b23126b5536a',X'01a2d609ef6571e1bd887b239702fde9',X'01a2d609ede2775fb28c6330238e32be',NULL,NULL,'都走到了，进去睡会吧',@seed_time - INTERVAL 1618 MINUTE),
  (X'01a2d609f02176bcb202bfe2df441cff',X'01a2d609ef6674c5afa1b2e49ad42a31',X'01a2d609edf5740b8c1f54501073fcfd',NULL,NULL,'我看到有人拿去问门卫了，你去问问',@seed_time - INTERVAL 1750 MINUTE),
  (X'01a2d609f022746aab5f567a2b3a5537',X'01a2d609ef6674c5afa1b2e49ad42a31',X'01a2d609edd876888ebb8fe101ee7786',X'01a2d609f02176bcb202bfe2df441cff',X'01a2d609f02176bcb202bfe2df441cff','刚去过 那是个镜头包🥲',@seed_time - INTERVAL 1717 MINUTE),
  (X'01a2d609f02374f2bbf291e22c4cfe04',X'01a2d609ef677690a73b98bc0ab08491',X'01a2d609edcf755993a4f174eb820003',NULL,NULL,'有左手的吗',@seed_time - INTERVAL 2014 MINUTE),
  (X'01a2d609f02472ffa37be94fdd719d17',X'01a2d609ef677690a73b98bc0ab08491',X'01a2d609edf875259dce5b1329ccd116',X'01a2d609f02374f2bbf291e22c4cfe04',X'01a2d609f02374f2bbf291e22c4cfe04','有个左手的，咋了',@seed_time - INTERVAL 2009 MINUTE),
  (X'01a2d609f026718f811e3a142c441248',X'01a2d609ef677690a73b98bc0ab08491',X'01a2d609edcf755993a4f174eb820003',X'01a2d609f02472ffa37be94fdd719d17',X'01a2d609f02374f2bbf291e22c4cfe04','想练练接发，给我留个坑！',@seed_time - INTERVAL 2001 MINUTE),
  (X'01a2d609f027764690dcbd0ad057d09b',X'01a2d609ef687145abfd55ded666d18d',X'01a2d609edda7784905a5fc48f0a0f1f',NULL,NULL,'我们班说问任课老师，每个班要求好像不一样',@seed_time - INTERVAL 2298 MINUTE),
  (X'01a2d609f028740a9a968c64f4ef5492',X'01a2d609ef687145abfd55ded666d18d',X'01a2d609edd9772b90eadd8dfd74d9fb',X'01a2d609f027764690dcbd0ad057d09b',X'01a2d609f027764690dcbd0ad057d09b','问了 下节课统一说',@seed_time - INTERVAL 2180 MINUTE),
  (X'01a2d609f02974b5bcc58e8eed80300b',X'01a2d609ef697259bb8efd801faa4ce6',X'01a2d609edee72fe9b4d9564a7f6437b',NULL,NULL,'8带线 65行不',@seed_time - INTERVAL 2388 MINUTE),
  (X'01a2d609f02a773d9f544a56ec7d3628',X'01a2d609ef697259bb8efd801faa4ce6',X'01a2d609edec74b9bb90068f7afd5af8',X'01a2d609f02974b5bcc58e8eed80300b',X'01a2d609f02974b5bcc58e8eed80300b','可以 操场见',@seed_time - INTERVAL 2330 MINUTE),
  (X'01a2d609f02b749999cc74d63f773153',X'01a2d609ef6a75468522f5ba9c94bde6',X'01a2d609edcb772e9ce66bd8403ac105',NULL,NULL,'我有，下周考完给你行吗',@seed_time - INTERVAL 2802 MINUTE),
  (X'01a2d609f02c774b9f7ee314bc2ff4dc',X'01a2d609ef6a75468522f5ba9c94bde6',X'01a2d609edd47098aad9111a56a9dbcf',X'01a2d609f02b749999cc74d63f773153',X'01a2d609f02b749999cc74d63f773153','不着急，你先考',@seed_time - INTERVAL 2790 MINUTE),
  (X'01a2d609f02d7673b4217e44353c6f96',X'01a2d609ef6b7695bb360648ba2726db',X'01a2d609edcc71aeb9ad416de5ad5f67',NULL,NULL,'哪一章的',@seed_time - INTERVAL 3220 MINUTE),
  (X'01a2d609f02f75b3804e94087282333b',X'01a2d609ef6b7695bb360648ba2726db',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609f02d7673b4217e44353c6f96',X'01a2d609f02d7673b4217e44353c6f96','事务，最后两页讲义',@seed_time - INTERVAL 3211 MINUTE),
  (X'01a2d609f03071baac752ba6a33ceebc',X'01a2d609ef6b7695bb360648ba2726db',X'01a2d609eddc728083fdc9a8a55948b4',X'01a2d609f02f75b3804e94087282333b',X'01a2d609f02d7673b4217e44353c6f96','我上学期考了，建议别赌',@seed_time - INTERVAL 3190 MINUTE),
  (X'01a2d609f03177958be31d9c820f68c6',X'01a2d609ef6b7695bb360648ba2726db',X'01a2d609ede2775fb28c6330238e32be',NULL,NULL,'下次自习一起看吧 我也不会',@seed_time - INTERVAL 3053 MINUTE),
  (X'01a2d609f03275278ca7c6bf9d7ca86b',X'01a2d609ef6b7695bb360648ba2726db',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609f03177958be31d9c820f68c6',X'01a2d609f03177958be31d9c820f68c6','好 我周末有空',@seed_time - INTERVAL 3010 MINUTE),
  (X'01a2d609f03371539c5dbe123e23f040',X'01a2d609ef6c761a81a713eb317278d7',X'01a2d609edd9772b90eadd8dfd74d9fb',NULL,NULL,'有目标有过程有量化指标 我觉得能讲',@seed_time - INTERVAL 3717 MINUTE),
  (X'01a2d609f03477f6ad78b14a127915db',X'01a2d609ef6e71439d9e1ce1f28b8f95',X'01a2d609eded710888559b5ce85556d8',NULL,NULL,'同一家店怎么每个帖子报的价不一样啊',@seed_time - INTERVAL 4036 MINUTE),
  (X'01a2d609f03576e9a37010292532596d',X'01a2d609ef6e71439d9e1ce1f28b8f95',X'01a2d609edfa73ecb882137118107238',X'01a2d609f03477f6ad78b14a127915db',X'01a2d609f03477f6ad78b14a127915db','看纸和装订，骑马钉便宜点',@seed_time - INTERVAL 4002 MINUTE),
  (X'01a2d609f03674f48d9710bb7733cd39',X'01a2d609ef6f718dad3eeeff5dcdd956',X'01a2d609edd47098aad9111a56a9dbcf',NULL,NULL,'收到，我会迟十分钟',@seed_time - INTERVAL 4220 MINUTE),
  (X'01a2d609f03770fdb9c3f9fd385bfe1a',X'01a2d609ef7375d6832a8a7d054ed8b3',X'01a2d609ede7775a809cbb9ad71a9956',NULL,NULL,'有没有可能我正好在赶早八',@seed_time - INTERVAL 6320 MINUTE),
  (X'01a2d609f03975659e908a05059af596',X'01a2d609ef7375d6832a8a7d054ed8b3',X'01a2d609edce714ba7ed95b0ef8a8f91',X'01a2d609f03770fdb9c3f9fd385bfe1a',X'01a2d609f03770fdb9c3f9fd385bfe1a','那先去上课哈哈哈',@seed_time - INTERVAL 6300 MINUTE),
  (X'01a2d609f03a7583a36a94035a56f9eb',X'01a2d609ef7474529c64fa3e30cb06a6',X'01a2d609ede172f2b802a75a384c9b3d',NULL,NULL,'还在吗',@seed_time - INTERVAL 6815 MINUTE),
  (X'01a2d609f03b76df912c1b2a3d73b910',X'01a2d609ef7474529c64fa3e30cb06a6',X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609f03a7583a36a94035a56f9eb',X'01a2d609f03a7583a36a94035a56f9eb','刚被同门抱走了',@seed_time - INTERVAL 6789 MINUTE),
  (X'01a2d609f03c72fea0bd287b4690f061',X'01a2d609ef7574699655ed05f548a544',X'01a2d609edd673e8a202672e6bb973e3',NULL,NULL,'偶尔用的话可以来借我们的，周末要摆摊不外借',@seed_time - INTERVAL 8213 MINUTE),
  (X'01a2d609f03d74dab9ea059038c3c7f0',X'01a2d609ef76762e8393dd839ac35998',X'01a2d609edf376199ccccd14d4d10cb6',NULL,NULL,'等一下 我找了两天',@seed_time - INTERVAL 10240 MINUTE),
  (X'01a2d609f03e74259e84d206ec884462',X'01a2d609ef76762e8393dd839ac35998',X'01a2d609edeb70b1b5e5a682e61e16bd',X'01a2d609f03d74dab9ea059038c3c7f0',X'01a2d609f03d74dab9ea059038c3c7f0','原来是你！下午给你带过去',@seed_time - INTERVAL 10107 MINUTE);

INSERT INTO replies(id,post_id,author_id,parent_reply_id,root_reply_id,content,created_at) VALUES
  (X'01a2d609f0db74698273a5e98174a685',X'01a2d609ef7870af94a3ddc6d929582f',X'01a2d609edd775b38f1747b47a948533',NULL,NULL,'你看下他电脑上在跑啥',@seed_time - INTERVAL 4509 MINUTE),
  (X'01a2d609f0dc72c3a2d1aa58319e002d',X'01a2d609ef7870af94a3ddc6d929582f',X'01a2d609edf771faa10fda5c8cf474ff',NULL,NULL,'我感觉跟我们做的不太沾边',@seed_time - INTERVAL 4246 MINUTE),
  (X'01a2d609f0dd70d7b75cc1ff26ff20f9',X'01a2d609ef7870af94a3ddc6d929582f',X'01a2d609edec74b9bb90068f7afd5af8',X'01a2d609f0db74698273a5e98174a685',X'01a2d609f0db74698273a5e98174a685','你们去年做的那个有录屏吗',@seed_time - INTERVAL 1673 MINUTE),
  (X'01a2d609f0de76469bf79d7aafad6165',X'01a2d609ef7870af94a3ddc6d929582f',X'01a2d609edee72fe9b4d9564a7f6437b',NULL,NULL,'学校内网你得说哪个校区',@seed_time - INTERVAL 1377 MINUTE),
  (X'01a2d609f0df7430a9aa12f34b155a18',X'01a2d609ef79712d8dfea657dfd3405a',X'01a2d609edf473a1a418c156204c4aff',NULL,NULL,'我也翻到这一条了',@seed_time - INTERVAL 707 MINUTE),
  (X'01a2d609f0e07742ad1b231281ba44fb',X'01a2d609ef79712d8dfea657dfd3405a',X'01a2d609edce714ba7ed95b0ef8a8f91',NULL,NULL,'求问方便转载到院刊吗',@seed_time - INTERVAL 643 MINUTE),
  (X'01a2d609f0e17638a7286ebffed771c3',X'01a2d609ef79712d8dfea657dfd3405a',X'01a2d609edde715a9a8ade6de8934529',X'01a2d609f0e07742ad1b231281ba44fb',X'01a2d609f0e07742ad1b231281ba44fb','直接贴官网吧 我也没搞懂',@seed_time - INTERVAL 210 MINUTE),
  (X'01a2d609f0e27797bb448ef999b8a5e3',X'01a2d609ef79712d8dfea657dfd3405a',X'01a2d609edd07742bfba8857867d0ebc',NULL,NULL,'里面还有个鲨鱼的 我们选修课有组讲这个',@seed_time - INTERVAL 55 MINUTE),
  (X'01a2d609f0e373b4b16ab65376f59bb5',X'01a2d609ef7a7195ae2f73ab246de33b',X'01a2d609edf275dfb36a93820924b262',NULL,NULL,'https://math.mit.edu/~drew/alpoge-anon-claude/
看这页，41个陈述，拆出来59个定理，56是证明文件的数量',@seed_time - INTERVAL 482 MINUTE),
  (X'01a2d609f0e47625be400fe6685445a4',X'01a2d609ef7a7195ae2f73ab246de33b',X'01a2d609eddf7751813326b68f2ea113',NULL,NULL,'跟openai那个是一起的吗',@seed_time - INTERVAL 457 MINUTE),
  (X'01a2d609f0e67764bf224e1ca76cb5e8',X'01a2d609ef7a7195ae2f73ab246de33b',X'01a2d609edd9772b90eadd8dfd74d9fb',X'01a2d609f0e47625be400fe6685445a4',X'01a2d609f0e47625be400fe6685445a4','不是 你那个是另一个',@seed_time - INTERVAL 443 MINUTE),
  (X'01a2d609f0e773c8b18ef7536f8b057f',X'01a2d609ef7a7195ae2f73ab246de33b',X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609f0e373b4b16ab65376f59bb5',X'01a2d609f0e373b4b16ab65376f59bb5','这个网页我手机上往右拉了才发现还有一半',@seed_time - INTERVAL 210 MINUTE),
  (X'01a2d609f0e871868093410263a41d07',X'01a2d609ef7a7195ae2f73ab246de33b',X'01a2d609edd9772b90eadd8dfd74d9fb',X'01a2d609f0e373b4b16ab65376f59bb5',X'01a2d609f0e373b4b16ab65376f59bb5','谢谢！',@seed_time - INTERVAL 174 MINUTE),
  (X'01a2d609f0e972b2bb6795bd773c39b1',X'01a2d609ef7b70ecb14f9f43d3673e3b',X'01a2d609eddc728083fdc9a8a55948b4',NULL,NULL,'跑的是哪个配置？',@seed_time - INTERVAL 390 MINUTE),
  (X'01a2d609f0ea77b98df7b65700a0b1c3',X'01a2d609ef7b70ecb14f9f43d3673e3b',X'01a2d609edee72fe9b4d9564a7f6437b',X'01a2d609f0e972b2bb6795bd773c39b1',X'01a2d609f0e972b2bb6795bd773c39b1','我把链接和配置私你',@seed_time - INTERVAL 22 MINUTE),
  (X'01a2d609f0eb76869084e256ecf7e69d',X'01a2d609ef7b70ecb14f9f43d3673e3b',X'01a2d609edec74b9bb90068f7afd5af8',NULL,NULL,'显存多大',@seed_time - INTERVAL 11 MINUTE),
  (X'01a2d609f0ec7219a9e53fdc01dcbb97',X'01a2d609ef7c72c2b51493e454d8b9bb',X'01a2d609edf5740b8c1f54501073fcfd',NULL,NULL,'我们这周五才讲，助教说提问可以中文',@seed_time - INTERVAL 127 MINUTE),
  (X'01a2d609f0ed70ed8844d865c001ab06',X'01a2d609ef7c72c2b51493e454d8b9bb',X'01a2d609edd07742bfba8857867d0ebc',X'01a2d609f0ec7219a9e53fdc01dcbb97',X'01a2d609f0ec7219a9e53fdc01dcbb97','好 谢谢！',@seed_time - INTERVAL 35 MINUTE),
  (X'01a2d609f0ee728abad831b9d2422dfc',X'01a2d609ef7d778db635b546651820bf',X'01a2d609edd9772b90eadd8dfd74d9fb',NULL,NULL,'插眼',@seed_time - INTERVAL 46 MINUTE),
  (X'01a2d609f0ef729992791b532f7abfa0',X'01a2d609ef7e749c913a5ca0d47bae50',X'01a2d609edfa73ecb882137118107238',NULL,NULL,'导srt出来改',@seed_time - INTERVAL 235 MINUTE),
  (X'01a2d609f0f17742b03367d54628fe10',X'01a2d609ef7e749c913a5ca0d47bae50',X'01a2d609eded710888559b5ce85556d8',X'01a2d609f0ef729992791b532f7abfa0',X'01a2d609f0ef729992791b532f7abfa0','好的 我试一下',@seed_time - INTERVAL 90 MINUTE),
  (X'01a2d609f0f272afb1c904c162080db1',X'01a2d609ef7f739683909bb6698d0028',X'01a2d609edd47098aad9111a56a9dbcf',NULL,NULL,'你看看pdf第一页有没有时间和作者',@seed_time - INTERVAL 59 MINUTE),
  (X'01a2d609f0f377129e329c639bd15dee',X'01a2d609ef8070a9981736c0e35bcd76',X'01a2d609edcf755993a4f174eb820003',NULL,NULL,'你有锡的话我带烙铁来',@seed_time - INTERVAL 45 MINUTE),
  (X'01a2d609f0f4753aa70436c5039320ca',X'01a2d609ef8070a9981736c0e35bcd76',X'01a2d609ede172f2b802a75a384c9b3d',X'01a2d609f0f377129e329c639bd15dee',X'01a2d609f0f377129e329c639bd15dee','我有锡，私你了',@seed_time - INTERVAL 36 MINUTE),
  (X'01a2d609f0f575b7a11f199d08a6e49b',X'01a2d609ef817592a17e578fffccf2be',X'01a2d609edf473a1a418c156204c4aff',NULL,NULL,'翻了下好像得找老板',@seed_time - INTERVAL 1613 MINUTE),
  (X'01a2d609f0f6711b9064b97a0ab7487e',X'01a2d609ef8374ac9e548a3a605663af',X'01a2d609edf275dfb36a93820924b262',NULL,NULL,'有中文版吗',@seed_time - INTERVAL 1601 MINUTE),
  (X'01a2d609f0f7765f9652653630d51563',X'01a2d609ef857331adcd0b373cd9be3d',X'01a2d609edd9772b90eadd8dfd74d9fb',NULL,NULL,'正常',@seed_time - INTERVAL 1647 MINUTE),
  (X'01a2d609f0f876e187df4232b2b6a84b',X'01a2d609ef857331adcd0b373cd9be3d',X'01a2d609edcc71aeb9ad416de5ad5f67',NULL,NULL,'你看下终端还有没有在动',@seed_time - INTERVAL 10 MINUTE),
  (X'01a2d609f0f97184ae98c202a10eb11f',X'01a2d609ef8675d798fe40a00f3e9b06',X'01a2d609edec74b9bb90068f7afd5af8',NULL,NULL,'同蹲',@seed_time - INTERVAL 228 MINUTE),
  (X'01a2d609f0fa71e8bcb44474a9f8f274',X'01a2d609ef8975cd92af61219c204d40',X'01a2d609edd775b38f1747b47a948533',NULL,NULL,'斜面上跑的是轮子吧 算理论值的时候考虑轮子转动了吗',@seed_time - INTERVAL 52 MINUTE),
  (X'01a2d609f0fc75d89f2c007691bf5565',X'01a2d609ef8975cd92af61219c204d40',X'01a2d609ede172f2b802a75a384c9b3d',NULL,NULL,'我们组十几',@seed_time - INTERVAL 48 MINUTE),
  (X'01a2d609f0fd70d0864683c9580da6d8',X'01a2d609ef8975cd92af61219c204d40',X'01a2d609edcf755993a4f174eb820003',X'01a2d609f0fa71e8bcb44474a9f8f274',X'01a2d609f0fa71e8bcb44474a9f8f274','没有，直接用的gsinθ，我再去翻下讲义',@seed_time - INTERVAL 34 MINUTE),
  (X'01a2d609f0fe750fa885180efce1a807',X'01a2d609ef8b76cdbac640fc87ca7cf4',X'01a2d609ede2775fb28c6330238e32be',NULL,NULL,'我交给老师那份没删，引用到文章里的删了',@seed_time - INTERVAL 148 MINUTE),
  (X'01a2d609f0ff71e395ec37eb3bdd2a70',X'01a2d609ef8d73cd9adf98cbce9fbc99',X'01a2d609edcc71aeb9ad416de5ad5f67',NULL,NULL,'我们去年是自己讲',@seed_time - INTERVAL 45 MINUTE),
  (X'01a2d609f10075c2bbcf2bcfefff1bc4',X'01a2d609ef8d73cd9adf98cbce9fbc99',X'01a2d609ede7775a809cbb9ad71a9956',NULL,NULL,'哪个班',@seed_time - INTERVAL 38 MINUTE),
  (X'01a2d609f10173d1a4928e02e206e104',X'01a2d609ef8e73db8d0378814fc86e90',X'01a2d609ede9701b9b59c44370d19158',NULL,NULL,'先都转pdf',@seed_time - INTERVAL 926 MINUTE),
  (X'01a2d609f102774d86dbfbec7833d14c',X'01a2d609ef8f7589989af9aae719acc4',X'01a2d609ede7775a809cbb9ad71a9956',NULL,NULL,'现在期末都没考你当然看不懂408啊',@seed_time - INTERVAL 14 MINUTE),
  (X'01a2d609f10373b8839cd749bae6e6e1',X'01a2d609ef8f7589989af9aae719acc4',X'01a2d609edf771faa10fda5c8cf474ff',NULL,NULL,'先找个暑期吧 暑假结束再决定也行',@seed_time - INTERVAL 12 MINUTE),
  (X'01a2d609f10571d7945a55c1cb2a7837',X'01a2d609ef8f7589989af9aae719acc4',X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609f10373b8839cd749bae6e6e1',X'01a2d609f10373b8839cd749bae6e6e1','暑假结束再开始复习我觉得有点晚了',@seed_time - INTERVAL 1 MINUTE),
  (X'01a2d609f1067655b59d48a7ba90e457',X'01a2d609ef91756899d45c8719c6778d',X'01a2d609edda7784905a5fc48f0a0f1f',NULL,NULL,'还有吗',@seed_time - INTERVAL 434 MINUTE),
  (X'01a2d609f10776d0ae5ecc470523a8f7',X'01a2d609ef91756899d45c8719c6778d',X'01a2d609edd673e8a202672e6bb973e3',X'01a2d609f1067655b59d48a7ba90e457',X'01a2d609f1067655b59d48a7ba90e457','私',@seed_time - INTERVAL 413 MINUTE),
  (X'01a2d609f10875bb96fa1b71af5ba68a',X'01a2d609ef91756899d45c8719c6778d',X'01a2d609edd673e8a202672e6bb973e3',NULL,NULL,'没啦',@seed_time - INTERVAL 58 MINUTE),
  (X'01a2d609f109744fb60dda990e207724',X'01a2d609ef95741391fdea9b3c32797b',X'01a2d609edcf755993a4f174eb820003',NULL,NULL,'我们班发在课程平台的公告里',@seed_time - INTERVAL 991 MINUTE),
  (X'01a2d609f10a7039a3ed50a8771c7adb',X'01a2d609ef987046aa8518ee6bd1a728',X'01a2d609edd37214b8d062bfb14b5198',NULL,NULL,'80*40 右边有点起毛可以吗',@seed_time - INTERVAL 195 MINUTE),
  (X'01a2d609f10b742589169da2f66c8480',X'01a2d609ef987046aa8518ee6bd1a728',X'01a2d609edd775b38f1747b47a948533',X'01a2d609f10a7039a3ed50a8771c7adb',X'01a2d609f10a7039a3ed50a8771c7adb','可以的 私了',@seed_time - INTERVAL 136 MINUTE),
  (X'01a2d609f10c75b888763db626f5ba05',X'01a2d609ef9a73489eb6b2f48339a065',X'01a2d609edd876888ebb8fe101ee7786',NULL,NULL,'同一本书有什么关系',@seed_time - INTERVAL 288 MINUTE),
  (X'01a2d609f10d723ab995a692bdbddfa0',X'01a2d609ef9a73489eb6b2f48339a065',X'01a2d609edd47098aad9111a56a9dbcf',X'01a2d609f10c75b888763db626f5ba05',X'01a2d609f10c75b888763db626f5ba05','主要是老师上课还专门提过她那篇，我当时请假了',@seed_time - INTERVAL 237 MINUTE),
  (X'01a2d609f10e75729690285a51864fc2',X'01a2d609ef9b741b930c048f634a48cc',X'01a2d609ede57423bae1b63c8fef1fb5',NULL,NULL,'写你具体拿它做了什么呗',@seed_time - INTERVAL 138 MINUTE),
  (X'01a2d609f1107667af61d787236f9c8c',X'01a2d609ef9c7559831f7ff106336257',X'01a2d609edee72fe9b4d9564a7f6437b',NULL,NULL,'群码好像换了 我拉你',@seed_time - INTERVAL 610 MINUTE),
  (X'01a2d609f11175e7985f35490391634b',X'01a2d609ef9c7559831f7ff106336257',X'01a2d609edec74b9bb90068f7afd5af8',X'01a2d609f1107667af61d787236f9c8c',X'01a2d609f1107667af61d787236f9c8c','进去了 谢谢',@seed_time - INTERVAL 406 MINUTE),
  (X'01a2d609f12b7468b82200d9133e255a',X'01a2d609ef9d77e6ba796c655f6487fd',X'01a2d609edcc71aeb9ad416de5ad5f67',NULL,NULL,'这两门都得上吗 还是二选一',@seed_time - INTERVAL 183 MINUTE),
  (X'01a2d609f12d74068199340678493f27',X'01a2d609ef9d77e6ba796c655f6487fd',X'01a2d609edf771faa10fda5c8cf474ff',NULL,NULL,'我会先上计组，我们那会os实验默认你会前面的东西',@seed_time - INTERVAL 167 MINUTE),
  (X'01a2d609f12e76f787b707b392271f8a',X'01a2d609ef9d77e6ba796c655f6487fd',X'01a2d609eddc728083fdc9a8a55948b4',NULL,NULL,'我反而觉得计组不听课更痛苦。。尤其到后面',@seed_time - INTERVAL 130 MINUTE),
  (X'01a2d609f12f77ad80900cebaee87418',X'01a2d609ef9d77e6ba796c655f6487fd',X'01a2d609ede4737e980baaafac09c916',X'01a2d609f12b7468b82200d9133e255a',X'01a2d609f12b7468b82200d9133e255a','两门都要上，另一个打算大三下再修',@seed_time - INTERVAL 8 MINUTE),
  (X'01a2d609f11276fe8f1d68adb3e6e752',X'01a2d609ef9f7768a9e053cb06627742',X'01a2d609edd9772b90eadd8dfd74d9fb',NULL,NULL,'算啊',@seed_time - INTERVAL 365 MINUTE),
  (X'01a2d609f11377de92a556344498b765',X'01a2d609ef9f7768a9e053cb06627742',X'01a2d609edcc71aeb9ad416de5ad5f67',NULL,NULL,'算不算跟能不能看懂有什么关系',@seed_time - INTERVAL 294 MINUTE),
  (X'01a2d609f1147191b24f09245f0ab390',X'01a2d609ef9f7768a9e053cb06627742',X'01a2d609eddf7751813326b68f2ea113',X'01a2d609f11377de92a556344498b765',X'01a2d609f11377de92a556344498b765','就是我也不知道怎么跟他解释了',@seed_time - INTERVAL 247 MINUTE),
  (X'01a2d609f115771ab6b617ca4fd2d127',X'01a2d609ef9f7768a9e053cb06627742',X'01a2d609edf275dfb36a93820924b262',NULL,NULL,'那得先定义下谁看懂算看懂',@seed_time - INTERVAL 28 MINUTE);

INSERT INTO replies(id,post_id,author_id,parent_reply_id,root_reply_id,content,created_at) VALUES
  (X'01a2d609f11672d88affe5819a53d65a',X'01a2d609efa0720191cc893aa6b48d9b',X'01a2d609edec74b9bb90068f7afd5af8',NULL,NULL,'笑死小红书网友说应该叫：错误的探索与拨乱反正',@seed_time - INTERVAL 6 MINUTE),
  (X'01a2d609f117741ba82761cf4a74e014',X'01a2d609efa1761f9829b7b4d710252d',X'01a2d609edf771faa10fda5c8cf474ff',NULL,NULL,'我朋友也这么说',@seed_time - INTERVAL 15 MINUTE),
  (X'01a2d609f11974b9bd695ec00358573c',X'01a2d609efa1761f9829b7b4d710252d',X'01a2d609edd577429fc65b0d484354fd',NULL,NULL,'背锅是可以的吗',@seed_time - INTERVAL 14 MINUTE),
  (X'01a2d609f11a746ba6374b6f25947fa5',X'01a2d609efa37699bf9a4ec2b1ea220b',X'01a2d609ede172f2b802a75a384c9b3d',NULL,NULL,'四次加起来73分钟 你再想想',@seed_time - INTERVAL 32 MINUTE),
  (X'01a2d609f11b73a4b186fc0233379a61',X'01a2d609efa37699bf9a4ec2b1ea220b',X'01a2d609edd775b38f1747b47a948533',X'01a2d609f11a746ba6374b6f25947fa5',X'01a2d609f11a746ba6374b6f25947fa5','那个把断连的时间也算进去了啊',@seed_time - INTERVAL 22 MINUTE),
  (X'01a2d609f11c7163932f578380384378',X'01a2d609efa47329a3332a055a833ef6',X'01a2d609edec74b9bb90068f7afd5af8',NULL,NULL,'我也在找，官网只有介绍',@seed_time - INTERVAL 83 MINUTE),
  (X'01a2d609f11d73cda36632b97ac2a66e',X'01a2d609efa47329a3332a055a833ef6',X'01a2d609edee72fe9b4d9564a7f6437b',X'01a2d609f11c7163932f578380384378',X'01a2d609f11c7163932f578380384378','想看看怎么跟 Spike 对拍的，课设卡这两天了',@seed_time - INTERVAL 61 MINUTE),
  (X'01a2d609f11e73e48552a4ec04fd28cb',X'01a2d609efa47329a3332a055a833ef6',X'01a2d609edf771faa10fda5c8cf474ff',NULL,NULL,'同求',@seed_time - INTERVAL 50 MINUTE),
  (X'01a2d609f11f76628789b1d7b5f54121',X'01a2d609efa573518f1a7352a620eb91',X'01a2d609eddc728083fdc9a8a55948b4',NULL,NULL,'同问，导师转了链接没说别的',@seed_time - INTERVAL 102 MINUTE),
  (X'01a2d609f1207624b933f53981c3368b',X'01a2d609efa573518f1a7352a620eb91',X'01a2d609edcb772e9ce66bd8403ac105',NULL,NULL,'我也在等学院的消息',@seed_time - INTERVAL 22 MINUTE),
  (X'01a2d609f1217213bd151fa9b10f77f8',X'01a2d609efa773c8bf1137ffc6e5b728',X'01a2d609eddd7055b5ecd0a6e057dffb',NULL,NULL,'剪映导字幕',@seed_time - INTERVAL 157 MINUTE),
  (X'01a2d609f122711cb61e04c56320c725',X'01a2d609efa773c8bf1137ffc6e5b728',X'01a2d609ede9701b9b59c44370d19158',NULL,NULL,'你问问你们老师，我之前是课题组给报了',@seed_time - INTERVAL 41 MINUTE),
  (X'01a2d609f124754996afa9a802849363',X'01a2d609efa773c8bf1137ffc6e5b728',X'01a2d609edce714ba7ed95b0ef8a8f91',X'01a2d609f122711cb61e04c56320c725',X'01a2d609f122711cb61e04c56320c725','嗯我去问问',@seed_time - INTERVAL 5 MINUTE),
  (X'01a2d609f12570feba69137abaee6822',X'01a2d609efa870308f0a27713d94d694',X'01a2d609edf771faa10fda5c8cf474ff',NULL,NULL,'说下 我没打算骗hr，到时候可能得开实习证明',@seed_time - INTERVAL 33 MINUTE),
  (X'01a2d609f1267013bf5e6a03e88980bc',X'01a2d609efaa719a91b6159fb7148f65',X'01a2d609edf17634a70e0189c7d72b6c',NULL,NULL,'现在？',@seed_time - INTERVAL 286 MINUTE),
  (X'01a2d609f12776d7896cf899d8f97a22',X'01a2d609efaa719a91b6159fb7148f65',X'01a2d609ede07077b1faed0636794008',X'01a2d609f1267013bf5e6a03e88980bc',X'01a2d609f1267013bf5e6a03e88980bc','打到了 已解决',@seed_time - INTERVAL 12 MINUTE),
  (X'01a2d609f128747db400a966999bc358',X'01a2d609efab71819c01e5c245a70048',X'01a2d609edf5740b8c1f54501073fcfd',NULL,NULL,'你是不是坐靠窗那排的',@seed_time - INTERVAL 21 MINUTE),
  (X'01a2d609f12974399426b0cd5c7fca6e',X'01a2d609efab71819c01e5c245a70048',X'01a2d609edd577429fc65b0d484354fd',X'01a2d609f128747db400a966999bc358',X'01a2d609f128747db400a966999bc358','对！私你了',@seed_time - INTERVAL 18 MINUTE),
  (X'01a2d609f12a7755bb26ab6deff70bd8',X'01a2d609efad72328747d1345dc54236',X'01a2d609ede87490993ae3633227b7a7',NULL,NULL,'蹲',@seed_time - INTERVAL 37 MINUTE);

UPDATE posts SET pinned_reply_id=X'01a2d609f0e373b4b16ab65376f59bb5' WHERE id=X'01a2d609ef7a7195ae2f73ab246de33b';

UPDATE posts SET pinned_reply_id=X'01a2d609eff977669ca951a9e2996f27' WHERE id=X'01a2d609ef587584b7781fb635584b09';
UPDATE posts SET pinned_reply_id=X'01a2d609f01076e69d7fc5f5b07b989a' WHERE id=X'01a2d609ef60716a818cebf21334a1c6';

UPDATE posts SET pinned_reply_id=X'01a2d609f03f73d18b6b3197fbe915d8' WHERE id=X'01a2d609eedf74c4bfaed947a90a764d';
UPDATE posts SET pinned_reply_id=X'01a2d609f06b746fa72e36689b295ad5' WHERE id=X'01a2d609eef270bdb52b92441c07d42d';
UPDATE posts SET pinned_reply_id=X'01a2d609f06e70779ed60fc6ff4adb08' WHERE id=X'01a2d609eef3715394aed2c6071c5356';
UPDATE posts SET pinned_reply_id=X'01a2d609f07f765e96b0889ce76547e3' WHERE id=X'01a2d609eef97206b63bf242d0ff182a';
UPDATE posts SET pinned_reply_id=X'01a2d609f08f74eaaf22d548fecc36b2' WHERE id=X'01a2d609ef0171a4a1e3183543945b20';
UPDATE posts SET pinned_reply_id=X'01a2d609f0a776f7af6b44aa922ba12b' WHERE id=X'01a2d609ef1376dda5f366c911781bf7';

INSERT INTO post_interactions(id,user_id,target_type,target_id,type,created_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), u.id,'POST',p.id,kind.action,
       TIMESTAMPADD(SECOND, TIMESTAMPDIFF(SECOND,p.created_at,@seed_time)*MOD(CRC32(u.id)*17+CRC32(p.id),97) DIV 100,p.created_at)
FROM posts p CROSS JOIN users u CROSS JOIN (SELECT 'LIKE' action UNION ALL SELECT 'MARK') kind
WHERE p.status='PUBLISHED' AND u.role='USER' AND u.id<>p.author_id
  AND MOD(CRC32(CONCAT(p.id,kind.action,u.id)),100) <
      CASE WHEN p.id=X'01a2d609efa0720191cc893aa6b48d9b' THEN IF(kind.action='LIKE' AND u.id=X'01a2d609edee72fe9b4d9564a7f6437b',100,0)
           WHEN p.id=X'01a2d609efa1761f9829b7b4d710252d' THEN IF(kind.action='LIKE' AND u.id IN (X'01a2d609edd07742bfba8857867d0ebc',X'01a2d609edd577429fc65b0d484354fd',X'01a2d609edf771faa10fda5c8cf474ff'),100,0)
           WHEN kind.action='MARK' THEN IF(p.id IN (X'01a2d609eedf74c4bfaed947a90a764d',X'01a2d609eee4765898992cdda13edcfb',X'01a2d609eef270bdb52b92441c07d42d',X'01a2d609eef3715394aed2c6071c5356',X'01a2d609ef0171a4a1e3183543945b20',X'01a2d609ef0b74f4b7f2c27583d7ea40',X'01a2d609ef397446b88eb17e497f5d57',X'01a2d609ef4974a099f4ca5456c5e0c9',X'01a2d609ef60716a818cebf21334a1c6',X'01a2d609ef7a7195ae2f73ab246de33b',X'01a2d609ef7d778db635b546651820bf'),18,MOD(CRC32(p.id),4))
           WHEN p.id IN (X'01a2d609eef1752c92cdc7307513532c',X'01a2d609ef107677bbe0ec7184b927dc',X'01a2d609ef3377c8a57501835ff04ae7',X'01a2d609ef4974a099f4ca5456c5e0c9',X'01a2d609ef4c755ea00f6190a8bb471a',X'01a2d609ef5477479c6a37bd16c02cf8',X'01a2d609ef597724a032ae5df314c3b3',X'01a2d609ef7a7195ae2f73ab246de33b') THEN 26
           WHEN p.created_at>@seed_time - INTERVAL 2 HOUR THEN MOD(CRC32(p.id),7)
           ELSE MOD(CRC32(p.id)*13,12) END;
INSERT INTO post_interactions(id,user_id,target_type,target_id,type,created_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), u.id,'REPLY',r.id,'LIKE',
       TIMESTAMPADD(SECOND, TIMESTAMPDIFF(SECOND,r.created_at,@seed_time)*MOD(CRC32(u.id)*19+CRC32(r.id),97) DIV 100,r.created_at)
FROM replies r CROSS JOIN users u
WHERE u.role='USER' AND u.id<>r.author_id
  AND MOD(CRC32(CONCAT(r.id,'/',u.id)),100)<IF(r.id IN (X'01a2d609f03f73d18b6b3197fbe915d8',X'01a2d609f05174f0a98133cc1a8e646d',X'01a2d609efb176b18ee013abe5951339',X'01a2d609efc375069fd4b865d6869df0',X'01a2d609efdc71f6b78f4b55fae02d32',X'01a2d609f0e373b4b16ab65376f59bb5'),18,MOD(CRC32(r.id),5));

UPDATE replies r SET like_count=(
  SELECT COUNT(*) FROM post_interactions i WHERE i.target_type='REPLY' AND i.target_id=r.id AND i.type='LIKE'
);

UPDATE posts SET updated_at=created_at+INTERVAL 30 MINUTE WHERE id IN (X'01a2d609ef6f718dad3eeeff5dcdd956',X'01a2d609ef7075d1bc849aab8d463352');
UPDATE posts SET updated_at=@seed_time - INTERVAL 78 HOUR WHERE id=X'01a2d609ef7170508559faba1f2b3bb2';
UPDATE posts SET updated_at=@seed_time - INTERVAL 85 HOUR WHERE id=X'01a2d609ef72727a84b3a954541e45d6';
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
  (X'01a2d609f13b74c9b565252a68f6dfb2',X'01a2d609edcb772e9ce66bd8403ac105','ERRAND','DIRECT_ACCEPT','杜厦一楼有个牛皮纸袋要带到逸夫楼','读书会的展签改完了，一共六张。借块硬纸板垫在底下行吗，我上次自己拿把角给折了','仙林','图书馆一楼服务台','逸夫楼连廊',@seed_time - INTERVAL 137 HOUR,@seed_time - INTERVAL 137 HOUR + INTERVAL 1 DAY,'ONLINE',NULL,20,'连廊有人等，六张齐了给我拍下交接单',1,'走东侧连廊避开楼梯口的人流，纸袋写着“展签二校”。',X'01a2d609edcc71aeb9ad416de5ad5f67',@seed_time - INTERVAL 151 HOUR,@seed_time - INTERVAL 148 HOUR,NULL,NULL,NULL,'COMPLETED',@seed_time - INTERVAL 155 HOUR,@seed_time - INTERVAL 148 HOUR),
  (X'01a2d609f13c7063a31e5d6b7240ae13',X'01a2d609edcc71aeb9ad416de5ad5f67','AGENCY','APPLICATION','去活动中心的帮交个借教室的单子','电子社装板子要分两拨，204和206都写在一张单子上了。窗口收完会给回执，麻烦看一眼别漏掉一间','仙林','学生活动中心值班窗',NULL,@seed_time + INTERVAL 12 HOUR,@seed_time + INTERVAL 12 HOUR + INTERVAL 1 DAY,'ONLINE',NULL,18,'拍回执，两个房间分别批没批跟我说下',0,NULL,X'01a2d609edcd72a3bdfa8bde4bbb63fa',@seed_time - INTERVAL 70 HOUR,NULL,NULL,NULL,NULL,'DISPUTED',@seed_time - INTERVAL 76 HOUR,@seed_time - INTERVAL 63 HOUR),
  (X'01a2d609f13d705699547ec20dab2a94',X'01a2d609edd673e8a202672e6bb973e3','AGENCY','APPLICATION','周二包饺子有空来接一下班吗','报名的同学进门自己签到，我得空出手分馅。饭点在门口帮看半小时就行','仙林','学生活动中心',NULL,@seed_time + INTERVAL 10 HOUR,@seed_time + INTERVAL 16 HOUR,'FREE',NULL,NULL,'人到齐把名单交给我',0,'从侧门进，找穿绿马甲的同学拿名单',NULL,NULL,NULL,NULL,NULL,NULL,'PENDING_REVIEW',@seed_time - INTERVAL 22 HOUR,@seed_time - INTERVAL 22 HOUR),
  (X'01a2d609f13e7107957582b9881e0aa3',X'01a2d609edce714ba7ed95b0ef8a8f91','ERRAND','APPLICATION','南门取两包节目单 有点赶','我们马上要联排了，印店说还得等一刻钟。有没有刚好往小剧场走的帮拿下，四十份已付','仙林','南门文印店','黑匣子剧场侧门',@seed_time - INTERVAL 112 HOUR,@seed_time - INTERVAL 112 HOUR + INTERVAL 1 DAY,'ONLINE',NULL,26,'侧门拿蓝夹子的场务收到两包就行',0,NULL,X'01a2d609edcf755993a4f174eb820003',@seed_time - INTERVAL 126 HOUR,NULL,@seed_time - INTERVAL 103 HOUR,'BREACH_REFUND',NULL,'CANCELLED',@seed_time - INTERVAL 130 HOUR,@seed_time - INTERVAL 103 HOUR),
  (X'01a2d609f13f735ebac3d63ba3877256',X'01a2d609edcf755993a4f174eb820003','AGENCY','DIRECT_ACCEPT','北边快递棚子晚上几点收啊','今晚九点才下课，谁在取大件帮瞄一眼门上贴的营业时间，谢了','仙林','北区快递站',NULL,@seed_time - INTERVAL 44 HOUR,@seed_time - INTERVAL 44 HOUR + INTERVAL 1 DAY,'FREE',NULL,NULL,'回个关门时间',0,NULL,NULL,NULL,NULL,@seed_time - INTERVAL 50 HOUR,'REQUESTER_CANCELLED',NULL,'CANCELLED',@seed_time - INTERVAL 62 HOUR,@seed_time - INTERVAL 50 HOUR),
  (X'01a2d609f141777db191f3e856dc1a77',X'01a2d609edd577429fc65b0d484354fd','AGENCY','APPLICATION','有偿蹲个讲座签到','同组俩人临时有实验，报名了去不了。能帮写一下名字么','鼓楼','鼓楼报告厅入口',NULL,@seed_time - INTERVAL 80 HOUR,@seed_time - INTERVAL 80 HOUR + INTERVAL 1 DAY,'ONLINE',NULL,12,'帮缺席的两个人签上',0,NULL,NULL,NULL,NULL,NULL,NULL,'讲座需本人现场登记，不能替缺席成员签到。','REJECTED',@seed_time - INTERVAL 98 HOUR,@seed_time - INTERVAL 95 HOUR),
  (X'01a2d609f142728ea2480c8036347fe7',X'01a2d609edcb772e9ce66bd8403ac105','TUTORING','APPLICATION','开卷资料排版求救','笔记是平板手写的，六页缩到一张A4正反面，打印出来公式糊了。电脑我带，想请熟悉PDF排版的来图书馆一起调一下，试印我付','仙林','图书馆一楼讨论区',NULL,@seed_time + INTERVAL 42 HOUR,@seed_time + INTERVAL 42 HOUR + INTERVAL 1 DAY,'ONLINE',NULL,24,'帮我排好正反面，试印一张能看清公式',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 16 HOUR,@seed_time - INTERVAL 16 HOUR),
  (X'01a2d609f1437777bec04b600c6e45d5',X'01a2d609edcc71aeb9ad416de5ad5f67','TUTORING','DIRECT_ACCEPT','Win 合盖外接显示器就没信号','拔掉扩展坞再插偶尔能亮，室友用这块屏没事。求一起排查，线和电脑我都带来','仙林','计算机楼开放工位',NULL,@seed_time + INTERVAL 5 DAY,@seed_time + INTERVAL 5 DAY + INTERVAL 1 DAY,'ONLINE',NULL,15,'能合盖用外屏，解决不了也告诉我卡在哪一步',0,NULL,X'01a2d609eddc728083fdc9a8a55948b4',@seed_time - INTERVAL 4 HOUR,NULL,NULL,NULL,NULL,'IN_PROGRESS',@seed_time - INTERVAL 46 HOUR,@seed_time - INTERVAL 4 HOUR),
  (X'01a2d609f1447376af14306dab6659d3',X'01a2d609edcb772e9ce66bd8403ac105','ERRAND','DIRECT_ACCEPT','有人从文院回杜厦吗，帮带三本书','室友在资料室等着，三本贴绿便签的散文集。我得在一楼排队打印，下楼就能接','仙林','文学院资料室','杜厦一楼',@seed_time + INTERVAL 60 HOUR,@seed_time + INTERVAL 60 HOUR + INTERVAL 1 DAY,'ONLINE',NULL,10,'三本交到我手里',0,NULL,X'01a2d609edcc71aeb9ad416de5ad5f67',@seed_time - INTERVAL 7 HOUR,NULL,NULL,NULL,NULL,'PENDING_CONFIRMATION',@seed_time - INTERVAL 42 HOUR,@seed_time - INTERVAL 2 HOUR),
  (X'01a2d609f145719f8e45f5480e1af205',X'01a2d609ede07077b1faed0636794008','ERRAND','DIRECT_ACCEPT','鼓楼求搬模型，长度快一米','评图要换教室，模型又宽又挡脸，我一个人抬下楼怕撞门。找个人一起托住另一头','鼓楼','建筑馆模型室','建筑馆展厅',@seed_time + INTERVAL 18 HOUR,@seed_time + INTERVAL 21 HOUR,'OFFLINE','请喝热可可',NULL,'屋顶别掉就好，送到展厅',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1367 MINUTE,@seed_time - INTERVAL 1367 MINUTE),
  (X'01a2d609f1467498bd858d92078abe34',X'01a2d609edd27035bd0f9cedfe8713da','TUTORING','APPLICATION','口译期末捞个搭档陪练','我翻译你问路，最好说到一半换目的地，我们一到这步就卡。练十五分钟，之后可以互换','仙林','外语楼共享桌',NULL,@seed_time + INTERVAL 37 HOUR,@seed_time + INTERVAL 53 HOUR,'FREE',NULL,NULL,'帮我听下哪句地名漏了',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1714 MINUTE,@seed_time - INTERVAL 1714 MINUTE),
  (X'01a2d609f147721d96f752ce6f156c72',X'01a2d609ede172f2b802a75a384c9b3d','AGENCY','APPLICATION','小车答辩前求借一根能传数据的安卓老线','手上两根只充电，串口死活不出来。Micro USB，电子楼用十分钟，当面还','仙林','电子楼开放实验室',NULL,@seed_time + INTERVAL 56 HOUR,@seed_time + INTERVAL 72 HOUR,'ONLINE',NULL,16,'电脑能识别就行，插上拍一下设备列表',1,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 9 HOUR,@seed_time - INTERVAL 9 HOUR),
  (X'01a2d609f148756b9a1309038fdb66f2',X'01a2d609eddd7055b5ecd0a6e057dffb','TUTORING','APPLICATION','有偿招一个试访，十分钟，聊食堂','想问鼓楼同学排队买饭一般等多久。室友说我每道题都在暗示她选很久，找没看过提纲的来试一下','鼓楼','社会学院楼下长桌',NULL,@seed_time + INTERVAL 25 HOUR,@seed_time + INTERVAL 41 HOUR,'ONLINE',NULL,12,'聊完把听着别扭的那两句标出来',1,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 2408 MINUTE,@seed_time - INTERVAL 2408 MINUTE),
  (X'01a2d609f1497567807b0ed014b0b727',X'01a2d609edde715a9a8ade6de8934529','ERRAND','DIRECT_ACCEPT','快递站回三组团带包猫粮','两公斤，取完柜子跟我说声。可以拿我小推车去，一起拿自己大件也行','仙林','仙林快递站','三组团',@seed_time + INTERVAL 44 HOUR,@seed_time + INTERVAL 47 HOUR,'FREE',NULL,NULL,'三组团楼下碰头',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 56 MINUTE,@seed_time - INTERVAL 56 MINUTE),
  (X'01a2d609f14b7327995c9b94885db4d4',X'01a2d609edcd72a3bdfa8bde4bbb63fa','AGENCY','APPLICATION','面试的案例题想找个人轮流当面试官','寒假实习二面要读材料当场讲，自己对镜子练老偷看稿。你要也在准备就一人十五分钟吧','鼓楼','南园自习室',NULL,@seed_time + INTERVAL 13 HOUR,@seed_time + INTERVAL 29 HOUR,'OFFLINE','我带两杯热豆浆',NULL,'互相问两轮，帮我记下卡住的地方',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 222 MINUTE,@seed_time - INTERVAL 222 MINUTE),
  (X'01a2d609f14c723aad7e98baadba137d',X'01a2d609edce714ba7ed95b0ef8a8f91','AGENCY','APPLICATION','蹲一个拿过相机的拍谢幕','我在台上没法拍，自己的单反和卡给你。最后鞠躬跟大合影各拍几张，前面可以坐着看','仙林','黑匣子剧场',NULL,@seed_time + INTERVAL 34 HOUR,@seed_time + INTERVAL 50 HOUR,'ONLINE',NULL,22,'全员入镜留两张清楚的',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1246 MINUTE,@seed_time - INTERVAL 1246 MINUTE),
  (X'01a2d609f14d72b5a143de6ee044888f',X'01a2d609edd775b38f1747b47a948533','ERRAND','DIRECT_ACCEPT','有经过工程楼的吗，帮还三把内六角','借来装椅子的，工具卷我给你扣在车把上。进门右转有个公共柜','仙林','四组团车棚','工程楼',@seed_time + INTERVAL 20 HOUR,@seed_time + INTERVAL 23 HOUR,'ONLINE',NULL,9,'交给看柜子的同学',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1593 MINUTE,@seed_time - INTERVAL 1593 MINUTE),
  (X'01a2d609f14e70b4ab1220fcc5666c3b',X'01a2d609ede372e6ac944653ff12f19e','AGENCY','APPLICATION','英语面试想找人互练','交换项目，全英文，每人轮流当面试官问十分钟。周末下午鼓楼见面，想练下被追问，不用准备稿子','鼓楼','南园',NULL,@seed_time + INTERVAL 39 HOUR,@seed_time + INTERVAL 55 HOUR,'FREE',NULL,NULL,'各练一轮，互相提建议',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1940 MINUTE,@seed_time - INTERVAL 1940 MINUTE),
  (X'01a2d609f14f75509440e4ccab78aa40',X'01a2d609edd47098aad9111a56a9dbcf','ERRAND','DIRECT_ACCEPT','文院去打印店顺手带本书','书脊裂了店里说能重新胶装，我跟老板约好了，带去放那就行不用等','仙林','文学院','南门图文店',@seed_time + INTERVAL 58 HOUR,@seed_time + INTERVAL 61 HOUR,'OFFLINE','顺带帮你付十页以内黑白打印',NULL,'书留在柜台报尾号',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 2287 MINUTE,@seed_time - INTERVAL 2287 MINUTE),
  (X'01a2d609f15073888332a0af4fce3b81',X'01a2d609edd37214b8d062bfb14b5198','TUTORING','APPLICATION','自行车链子总往外掉 求教怎么调','这周已经弄脏两条裤子了。变速一上最大盘就掉，借了工具，不知道该拧哪颗','仙林','东门车棚',NULL,@seed_time + INTERVAL 27 HOUR,@seed_time + INTERVAL 43 HOUR,'ONLINE',NULL,14,'教我调到换挡不再掉链',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 2634 MINUTE,@seed_time - INTERVAL 2634 MINUTE),
  (X'01a2d609f1517491955f1da0c339d730',X'01a2d609ede57423bae1b63c8fef1fb5','ERRAND','APPLICATION','有车筐的帮带下考研书','说好送给学妹了，数学加政治快十斤。她在六组团不太方便来拿','仙林','三组团','六组团',@seed_time + INTERVAL 15 HOUR,@seed_time + INTERVAL 18 HOUR,'ONLINE',NULL,11,'一袋书给她就行',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 135 MINUTE,@seed_time - INTERVAL 135 MINUTE),
  (X'01a2d609f15377d3b3408b5f98de7886',X'01a2d609eddc728083fdc9a8a55948b4','AGENCY','DIRECT_ACCEPT','求剪一个实验室开放日的演示视频','两路相机录的，想拼成左右分屏再加字幕。一共四分多钟，字幕文本我写好了。会PR就行，能来的带电脑到计科楼一起剪','仙林','计科楼',NULL,@seed_time + INTERVAL 53 HOUR,@seed_time + INTERVAL 69 HOUR,'ONLINE',NULL,19,'导出一份画面同步、有字幕的mp4',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 94 MINUTE,@seed_time - INTERVAL 94 MINUTE),
  (X'01a2d609f15470d2be34f74375e69fd5',X'01a2d609ede2775fb28c6330238e32be','ERRAND','DIRECT_ACCEPT','教院到仙I带一下我的电脑充电器','白色两脚的，忘在研讨室了，室友已经帮收好。我要连上三节课，电量剩百分之十二','仙林','教育学院','仙I门口',@seed_time + INTERVAL 7 HOUR,@seed_time + INTERVAL 10 HOUR,'ONLINE',NULL,8,'交到我这排就行',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 39 MINUTE,@seed_time - INTERVAL 39 MINUTE),
  (X'01a2d609f15575799c8df3d9695526fc',X'01a2d609edd876888ebb8fe101ee7786','AGENCY','APPLICATION','想给师姐拍答辩完的捧花照','我们两个人都想入镜，借个手帮按几张，人和北大楼都拍进去就行。我带相机','鼓楼','北大楼前',NULL,@seed_time + INTERVAL 10 HOUR,@seed_time + INTERVAL 26 HOUR,'ONLINE',NULL,13,'拍个合照再拍张竖的',1,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 2513 MINUTE,@seed_time - INTERVAL 2513 MINUTE),
  (X'01a2d609f15673c5a69fca02023c2806',X'01a2d609edda7784905a5fc48f0a0f1f','ERRAND','DIRECT_ACCEPT','化学楼还护目镜，顺路的接','上周借同组的，洗过装袋了。她下午在准备室，谁去上实验能带过去吗','仙林','二组团','化学楼',@seed_time + INTERVAL 29 HOUR,@seed_time + INTERVAL 32 HOUR,'FREE',NULL,NULL,'当面还给她',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 310 MINUTE,@seed_time - INTERVAL 310 MINUTE),
  (X'01a2d609f15777f19ee043a1fee09f45',X'01a2d609ede4737e980baaafac09c916','TUTORING','APPLICATION','双子座那晚的照片怎么批量筛飞机','八百多张，肉眼看累了。有没有人用过堆栈软件，想照着试几十张。可以教你调色','仙林','天文楼',NULL,@seed_time + INTERVAL 48 HOUR,@seed_time + INTERVAL 64 HOUR,'FREE',NULL,NULL,'能把连续几张里移动的亮线找出来',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 657 MINUTE,@seed_time - INTERVAL 657 MINUTE),
  (X'01a2d609f15874319b0f306aa937c4e9',X'01a2d609edcf755993a4f174eb820003','ERRAND','APPLICATION','闲置区收了张折叠桌，想找个带车的','卖家在四组团，折起来大概六十乘四十，我在物理楼楼下接。手提也行有点沉','仙林','四组团','物理楼',@seed_time + INTERVAL 17 HOUR,@seed_time + INTERVAL 20 HOUR,'ONLINE',NULL,17,'桌腿别磕弯，楼下交给我',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 407 MINUTE,@seed_time - INTERVAL 407 MINUTE),
  (X'01a2d609f15973c5b7068d7bbe8791cd',X'01a2d609edd27035bd0f9cedfe8713da','AGENCY','APPLICATION','法语角缺一个人扮服务员','练点餐，帮我照菜单报两次今天没有这个菜。会说中文就行，旁边有人翻译','仙林','外语楼',NULL,@seed_time + INTERVAL 36 HOUR,@seed_time + INTERVAL 52 HOUR,'OFFLINE','结束请吃蛋挞',NULL,'跟两组同学各走一轮',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1351 MINUTE,@seed_time - INTERVAL 1351 MINUTE),
  (X'01a2d609f15a77ae9ba4635b73f23bc0',X'01a2d609edcd72a3bdfa8bde4bbb63fa','ERRAND','DIRECT_ACCEPT','南园帮带一盒蛋挞到北大楼','已经买好了我室友手上拿着，下课要赶校车来不及走回去。轻点放还热的','鼓楼','南园','北大楼',@seed_time + INTERVAL 24 HOUR,@seed_time + INTERVAL 27 HOUR,'ONLINE',NULL,7,'门口递给我',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 2045 MINUTE,@seed_time - INTERVAL 2045 MINUTE),
  (X'01a2d609f15c739daef61afcfa79b45b',X'01a2d609eddd7055b5ecd0a6e057dffb','AGENCY','APPLICATION','找个手机小屏的试填毕业问卷','我这边电脑上正常，舍友手机点不到量表最右边一列，想再确认下。测试链接乱选就行','鼓楼','鼓楼图书馆',NULL,@seed_time + INTERVAL 43 HOUR,@seed_time + INTERVAL 59 HOUR,'FREE',NULL,NULL,'告诉我屏幕尺寸和能不能选到最右边',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 2392 MINUTE,@seed_time - INTERVAL 2392 MINUTE),
  (X'01a2d609f15d7542bd328776d667a71c',X'01a2d609ede07077b1faed0636794008','TUTORING','APPLICATION','CAD 出图救急，窗框细得像根头发','屏幕上看是正常的，打印预览看不见。我想自己把最后一版打出来，带我过一次打印样式吧','鼓楼','建筑馆',NULL,@seed_time + INTERVAL 12 HOUR,@seed_time + INTERVAL 28 HOUR,'ONLINE',NULL,21,'换张图我能自己调好线宽',1,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 189 MINUTE,@seed_time - INTERVAL 189 MINUTE),
  (X'01a2d609f15e77719e2798b513ced211',X'01a2d609edd9772b90eadd8dfd74d9fb','AGENCY','DIRECT_ACCEPT','线代自习搭子再来一个','周三下午数学楼，手里有去年的回忆版，约好一起做两小时，做完互相对一下。不用提前打印我多带一份','仙林','数学楼',NULL,@seed_time + INTERVAL 36 HOUR,@seed_time + INTERVAL 52 HOUR,'FREE',NULL,NULL,'一起做完一套卷子再对答案',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 18 MINUTE,@seed_time - INTERVAL 18 MINUTE),
  (X'01a2d609f15f73e68b9f147f9ffc45d9',X'01a2d609ede172f2b802a75a384c9b3d','ERRAND','DIRECT_ACCEPT','四食堂帮带两个小电机','同学中午在四食堂吃饭，我没空去取。有没有顺路回电子楼的','仙林','四食堂','电子楼',@seed_time + INTERVAL 50 HOUR,@seed_time + INTERVAL 53 HOUR,'ONLINE',NULL,12,'到楼下喊我',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 73 MINUTE,@seed_time - INTERVAL 73 MINUTE),
  (X'01a2d609f160722eb8bbfc82fc58ebc3',X'01a2d609ede372e6ac944653ff12f19e','TUTORING','APPLICATION','想练一次英文自我介绍 换中文陪练','寒假准备去交换，口语面试要求一分半。我背稿子刚好两分钟，想听听哪段可以删','鼓楼','南园自习区',NULL,@seed_time + INTERVAL 19 HOUR,@seed_time + INTERVAL 35 HOUR,'FREE',NULL,NULL,'掐个表帮我压到九十秒',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1230 MINUTE,@seed_time - INTERVAL 1230 MINUTE),
  (X'01a2d609f161713b89bbe51531e3cb95',X'01a2d609edce714ba7ed95b0ef8a8f91','ERRAND','DIRECT_ACCEPT','带一个装西装的袋子去排练厅','借同学的主持人衣服，裁缝店刚改好。拿着衣架上面那个钩子走，裤子容易滑','仙林','南门裁缝店','排练厅侧门',@seed_time + INTERVAL 38 HOUR,@seed_time + INTERVAL 41 HOUR,'OFFLINE','请一杯热奶茶',NULL,'衣服裤子都给侧门主持人',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1577 MINUTE,@seed_time - INTERVAL 1577 MINUTE),
  (X'01a2d609f16270e8991c2a40f300900f',X'01a2d609edd775b38f1747b47a948533','TUTORING','DIRECT_ACCEPT','键盘热插拔底座松了 有人会焊吗','有块旧板能练，想学一下怎么固定，之前一插轴就给顶下去了','仙林','电子楼',NULL,@seed_time + INTERVAL 57 HOUR,@seed_time + INTERVAL 73 HOUR,'ONLINE',NULL,10,'我能自己在废板上焊回去一个底座',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1924 MINUTE,@seed_time - INTERVAL 1924 MINUTE),
  (X'01a2d609f163725cbec9da7ae43a314c',X'01a2d609edd07742bfba8857867d0ebc','ERRAND','DIRECT_ACCEPT','鼓楼回南园的帮带一件白大褂','早上忘拿，已经洗净装袋了。经过教学楼北门的话我让朋友拿下来','鼓楼','教学楼北门','南园',@seed_time + INTERVAL 26 HOUR,@seed_time + INTERVAL 29 HOUR,'FREE',NULL,NULL,'南园门口碰面交给我',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 2271 MINUTE,@seed_time - INTERVAL 2271 MINUTE),
  (X'01a2d609f1647184a903547e61058ce9',X'01a2d609ede57423bae1b63c8fef1fb5','AGENCY','APPLICATION','考研书一大箱想借个行李秤','想走快递寄回家，网点让我先估个重量。我抬箱子，你帮我看一眼表就行','仙林','三组团',NULL,@seed_time + INTERVAL 45 HOUR,@seed_time + INTERVAL 61 HOUR,'ONLINE',NULL,9,'称个大概，报个公斤数',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 381 MINUTE,@seed_time - INTERVAL 381 MINUTE),
  (X'01a2d609f1667702baec78755a69a800',X'01a2d609eddf7751813326b68f2ea113','ERRAND','DIRECT_ACCEPT','杜厦还书两本，快到期了','晚上在排练，借的两本哲学史今天得还。机器上有一本可能得多扫一次','仙林','小剧场','杜厦自助还书机',@seed_time + INTERVAL 14 HOUR,@seed_time + INTERVAL 17 HOUR,'ONLINE',NULL,6,'看见两本还书成功再走',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 415 MINUTE,@seed_time - INTERVAL 415 MINUTE),
  (X'01a2d609f1677589add7f63eb3b35f7a',X'01a2d609eddc728083fdc9a8a55948b4','TUTORING','APPLICATION','训练一断就要重跑 怎么从上次接着训','会存模型了，加载回来学习率又变回最开始的，求会 PyTorch 的同学看一眼我写的保存部分','仙林','计科楼',NULL,@seed_time + INTERVAL 40 HOUR,@seed_time + INTERVAL 56 HOUR,'ONLINE',NULL,16,'中断再启动，步数和学习率能接上',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 155 MINUTE,@seed_time - INTERVAL 155 MINUTE),
  (X'01a2d609f168772587a2a3f7f4042f6e',X'01a2d609edd37214b8d062bfb14b5198','AGENCY','DIRECT_ACCEPT','求带个延长线到测绘课展示教室试试','我们组做了校园地图，想投屏走一遍路线。讲台接口刚好在另一头，有人能借两米的 HDMI 线试五分钟吗','仙林','地理楼一楼',NULL,@seed_time + INTERVAL 52 HOUR,@seed_time + INTERVAL 68 HOUR,'FREE',NULL,NULL,'试完就还，看看能不能把地图投出来',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1109 MINUTE,@seed_time - INTERVAL 1109 MINUTE),
  (X'01a2d609f1697685b778e3ec13bd5031',X'01a2d609ede2775fb28c6330238e32be','TUTORING','APPLICATION','教资试讲互练，有人吗','小学数学，抽了个分数的初步认识。希望你中途突然问我一道题，我再陪你练一轮','仙林','教育学院',NULL,@seed_time + INTERVAL 21 HOUR,@seed_time + INTERVAL 37 HOUR,'FREE',NULL,NULL,'各讲十分钟，互相提问',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 82 MINUTE,@seed_time - INTERVAL 82 MINUTE),
  (X'01a2d609f16a70cda642f7642ce15055',X'01a2d609edd47098aad9111a56a9dbcf','AGENCY','APPLICATION','借个扫描仪扫书里两页插图','手机拍得中间那条缝太黑了。带书去找你，能扫到装订线附近最好','仙林','文学院',NULL,@seed_time + INTERVAL 22 HOUR,@seed_time + INTERVAL 38 HOUR,'ONLINE',NULL,8,'两张图边上的字都清楚',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 1803 MINUTE,@seed_time - INTERVAL 1803 MINUTE),
  (X'01a2d609f16b771ab969fed27ca166c2',X'01a2d609edd876888ebb8fe101ee7786','ERRAND','DIRECT_ACCEPT','鼓楼往南园捎把伞','朋友把透明长柄伞落在我这了，她晚上要赶车。从北大楼走的同学帮个忙','鼓楼','北大楼','南园',@seed_time + INTERVAL 9 HOUR,@seed_time + INTERVAL 12 HOUR,'FREE',NULL,NULL,'南园门口给她就好',0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'OPEN',@seed_time - INTERVAL 2150 MINUTE,@seed_time - INTERVAL 2150 MINUTE);

INSERT INTO tasks(id,requester_id,category,matching_mode,title,description,campus,location,delivery_location,deadline,delivery_deadline,reward_type,reward_amount,reward_description,completion_standard,requires_proof,status,created_at,updated_at) VALUES
  (X'01a2d609f16c77c5b88a27bed82a3b81',X'01a2d609edeb70b1b5e5a682e61e16bd','ERRAND','DIRECT_ACCEPT','排练室到小剧场捎俩谱架','改地方排了，两只折叠的已经塞进一个袋子了。走后门近，到了喊我','浦口','艺术楼琴房','小剧场侧门',@seed_time + INTERVAL 8 HOUR,@seed_time + INTERVAL 32 HOUR,'ONLINE',12,NULL,'侧门给我就行',0,'OPEN',@seed_time - INTERVAL 178 MINUTE,@seed_time - INTERVAL 178 MINUTE),
  (X'01a2d609f16d748785aea613c65e4fc8',X'01a2d609edec74b9bb90068f7afd5af8','TUTORING','APPLICATION','苏州找个一起复习 Python 上机的','想把前面几次实验从头敲一遍，碰到报错一起看。这周找个下午两点到五点，公教那边有人一起吗','苏州','公共教学楼讨论区',NULL,@seed_time + INTERVAL 35 HOUR,@seed_time + INTERVAL 59 HOUR,'FREE',NULL,NULL,'一起过完文件读写和画图两次实验',0,'OPEN',@seed_time - INTERVAL 47 MINUTE,@seed_time - INTERVAL 47 MINUTE),
  (X'01a2d609f16e7613bd3ef35bba151490',X'01a2d609edcf755993a4f174eb820003','AGENCY','DIRECT_ACCEPT','陪我打会左手球，半小时','羽毛球考试抽的搭档左撇子，想先适应下接发，球我带','仙林','体育馆门口',NULL,@seed_time + INTERVAL 4 HOUR,@seed_time + INTERVAL 28 HOUR,'OFFLINE',NULL,'饮料我带，你挑口味。','接发各练几轮就行',0,'OPEN',@seed_time - INTERVAL 101 MINUTE,@seed_time - INTERVAL 101 MINUTE),
  (X'01a2d609f17070498d85e545fa5e0801',X'01a2d609edce714ba7ed95b0ef8a8f91','AGENCY','APPLICATION','篮球年终推送缺几张竖图','期末最后一场，想拍点投篮瞬间，编辑说横版的放不下。求个有长焦的','仙林','篮球场',NULL,@seed_time + INTERVAL 52 HOUR,@seed_time + INTERVAL 76 HOUR,'ONLINE',28,NULL,'挑三张，最好上面能压一行标题',1,'OPEN',@seed_time - INTERVAL 136 MINUTE,@seed_time - INTERVAL 136 MINUTE),
  (X'01a2d609f17177f1be693339d165a5a5',X'01a2d609edee72fe9b4d9564a7f6437b','ERRAND','DIRECT_ACCEPT','做显示器底座的脚垫到了，求带','快递站两个小信封，我在打磨走不开。放包里就行不怕压','苏州','快递站东侧','创客空间一楼',@seed_time + INTERVAL 19 HOUR,@seed_time + INTERVAL 43 HOUR,'ONLINE',6,NULL,'创客空间楼下给我',0,'OPEN',@seed_time - INTERVAL 203 MINUTE,@seed_time - INTERVAL 203 MINUTE),
  (X'01a2d609f17270369af5c5a93521b031',X'01a2d609edd47098aad9111a56a9dbcf','TUTORING','APPLICATION','想学手机拍书，怎么拍都是黄的','卖书被问是不是受潮，实际纸还是白的。能借我十分钟看看白平衡怎么调吗','仙林','图书馆西连廊',NULL,@seed_time + INTERVAL 44 HOUR,@seed_time + INTERVAL 68 HOUR,'ONLINE',16,NULL,'我能把那两本书重拍清楚',0,'OPEN',@seed_time - INTERVAL 252 MINUTE,@seed_time - INTERVAL 252 MINUTE),
  (X'01a2d609f173735d8daca539ce6ce421',X'01a2d609edcd72a3bdfa8bde4bbb63fa','ERRAND','DIRECT_ACCEPT','文印店取一份期末论文','两份装订在一起的那袋是我的，一份给老师一份我留着，已经结过账','鼓楼','南门文印店','东楼门厅',@seed_time + INTERVAL 12 HOUR,@seed_time + INTERVAL 36 HOUR,'ONLINE',7,NULL,'东楼门口给我两本',0,'OPEN',@seed_time - INTERVAL 297 MINUTE,@seed_time - INTERVAL 297 MINUTE),
  (X'01a2d609f17476a4b9d9e2e9f9b21972',X'01a2d609eded710888559b5ce85556d8','AGENCY','APPLICATION','食堂拌面试吃，借双手上镜','想拍筷子把拌面挑起来的画面。我得自己举手机。只拍手，面请你吃','浦口','学生食堂二楼',NULL,@seed_time + INTERVAL 68 HOUR,@seed_time + INTERVAL 92 HOUR,'OFFLINE',NULL,'拌面我请','拍到一段拌匀夹起来的就行',0,'OPEN',@seed_time - INTERVAL 342 MINUTE,@seed_time - INTERVAL 342 MINUTE),
  (X'01a2d609f175768dacc04b9653d77c79',X'01a2d609edd07742bfba8857867d0ebc','ERRAND','DIRECT_ACCEPT','校车下来捎件实验服','同学从仙林带过来的，我要在北门上课来不及去站台，纸袋带蓝色贴纸','鼓楼','校车停靠点','教学楼北门',@seed_time + INTERVAL 7 HOUR,@seed_time + INTERVAL 31 HOUR,'ONLINE',8,NULL,'衣服和笔记一起给我',0,'OPEN',@seed_time - INTERVAL 429 MINUTE,@seed_time - INTERVAL 429 MINUTE),
  (X'01a2d609f1767761842c2abcc56a24f4',X'01a2d609edd9772b90eadd8dfd74d9fb','TUTORING','APPLICATION','会网球发球的捞一下','每次球一抛我就往前栽，期末还得靠这个拿分。带一筐球来，互相喂也行','仙林','网球场外侧',NULL,@seed_time + INTERVAL 81 HOUR,@seed_time + INTERVAL 105 HOUR,'ONLINE',24,NULL,'帮我看下抛球往哪边偏',0,'OPEN',@seed_time - INTERVAL 480 MINUTE,@seed_time - INTERVAL 480 MINUTE),
  (X'01a2d609f17770f1942779acaa5218d9',X'01a2d609ede07077b1faed0636794008','AGENCY','APPLICATION','建筑模型拍照缺个帮忙举反光板的','明天就要评图了，模型上几棵树把门挡得严严实实。我有白卡，来帮照亮一下入口，二十分钟','鼓楼','建筑馆模型室',NULL,@seed_time + INTERVAL 31 HOUR,@seed_time + INTERVAL 55 HOUR,'ONLINE',32,NULL,'跟我一起拍完正面侧面和俯拍',1,'OPEN',@seed_time - INTERVAL 606 MINUTE,@seed_time - INTERVAL 606 MINUTE),
  (X'01a2d609f1787259a75940d8c708a5bb',X'01a2d609edd673e8a202672e6bb973e3','AGENCY','DIRECT_ACCEPT','谁在杜厦有长尾夹 分我两个','装订厚度超了，订书机根本按不动。可以拿我刚买的便利贴换','仙林','杜厦打印区',NULL,@seed_time + INTERVAL 109 HOUR,@seed_time + INTERVAL 133 HOUR,'FREE',NULL,NULL,'大号两个就够',0,'OPEN',@seed_time - INTERVAL 699 MINUTE,@seed_time - INTERVAL 699 MINUTE),
  (X'01a2d609f17974c18b8db7266d2ebd7d',X'01a2d609edeb70b1b5e5a682e61e16bd','TUTORING','APPLICATION','录进去的贝斯只有左耳有声','耳机换过了，怀疑声卡输入那里选错了。今晚有人能带我试一下吗，东西都带齐','浦口','艺术楼听音室',NULL,@seed_time + INTERVAL 96 HOUR,@seed_time + INTERVAL 120 HOUR,'ONLINE',26,NULL,'再录一小段两边耳机都能听到',0,'OPEN',@seed_time - INTERVAL 819 MINUTE,@seed_time - INTERVAL 819 MINUTE),
  (X'01a2d609f17b7680a947c7a4be26e505',X'01a2d609edd37214b8d062bfb14b5198','ERRAND','DIRECT_ACCEPT','东门救急 借个打气筒','胎瘪得厉害，车协柜子里那根长的应该还在，经过的人帮带一下，打完我去还','仙林','车协工具柜','东门停车棚',@seed_time + INTERVAL 9 HOUR,@seed_time + INTERVAL 12 HOUR,'OFFLINE',NULL,'给你带瓶热牛奶','东门车棚给我',0,'OPEN',@seed_time - INTERVAL 104 MINUTE,@seed_time - INTERVAL 104 MINUTE),
  (X'01a2d609f17c7323ac730d1be17c41af',X'01a2d609ede57423bae1b63c8fef1fb5','AGENCY','APPLICATION','八百米补测想找人帮掐表','四个女生一起，分两组跑，想知道第一圈到底跑多快，手机也行','仙林','田径场终点线',NULL,@seed_time + INTERVAL 64 HOUR,@seed_time + INTERVAL 88 HOUR,'ONLINE',13,NULL,'每人记下第一圈和最后总时间',0,'OPEN',@seed_time - INTERVAL 1000 MINUTE,@seed_time - INTERVAL 1000 MINUTE),
  (X'01a2d609f17d7254862b9a96c89b8649',X'01a2d609ede372e6ac944653ff12f19e','ERRAND','DIRECT_ACCEPT','鼓楼帮取花，赶答辩合照','订的三枝洋桔梗白纸包的，店员知道。北大楼台阶那里等你，别拎倒了','鼓楼','汉口路花店','北大楼',@seed_time + INTERVAL 28 HOUR,@seed_time + INTERVAL 52 HOUR,'ONLINE',9,NULL,'合影前拿到花',0,'OPEN',@seed_time - INTERVAL 1172 MINUTE,@seed_time - INTERVAL 1172 MINUTE),
  (X'01a2d609f17e74e0a7507ff358c5adb9',X'01a2d609edec74b9bb90068f7afd5af8','AGENCY','APPLICATION','求个六分半稳定的带跑三公里','西区操场，我一个人第一公里就跑到五分多，后面只想走。这两天早上行吗','苏州','操场西看台',NULL,@seed_time + INTERVAL 140 HOUR,@seed_time + INTERVAL 164 HOUR,'ONLINE',16,NULL,'带我匀速跑完就好',0,'OPEN',@seed_time - INTERVAL 1376 MINUTE,@seed_time - INTERVAL 1376 MINUTE),
  (X'01a2d609f17f744cbd60c4cfc7ee4c7b',X'01a2d609edda7784905a5fc48f0a0f1f','ERRAND','APPLICATION','有车的来，捎两捆实验本','两个班的，十六本。扎好了，有点重。我在化学楼门口接你','仙林','教材科门口','化学楼大厅',@seed_time + INTERVAL 73 HOUR,@seed_time + INTERVAL 97 HOUR,'ONLINE',11,NULL,'两捆本子给我',0,'OPEN',@seed_time - INTERVAL 1563 MINUTE,@seed_time - INTERVAL 1563 MINUTE),
  (X'01a2d609f18075d4b4b16f115e536f46',X'01a2d609eddd7055b5ecd0a6e057dffb','AGENCY','APPLICATION','访谈前能陪我在社区读几句话吗','那边上午合唱，窗边又临街。想录两段试试坐哪个位置好，试听完就删','鼓楼','社区活动室门口',NULL,@seed_time + INTERVAL 126 HOUR,@seed_time + INTERVAL 150 HOUR,'ONLINE',30,NULL,'挑个能听清声音的座位',0,'OPEN',@seed_time - INTERVAL 1643 MINUTE,@seed_time - INTERVAL 1643 MINUTE),
  (X'01a2d609f18175c2bbe7ebbce1adc768',X'01a2d609eded710888559b5ce85556d8','ERRAND','DIRECT_ACCEPT','快递站取一箱布丁杯','给排练的同学做甜品，六个空玻璃瓶，有隔板。我去食堂门口接','浦口','快递站','食堂南门',@seed_time + INTERVAL 77 HOUR,@seed_time + INTERVAL 101 HOUR,'ONLINE',10,NULL,'到了一起开箱看看碎没',0,'OPEN',@seed_time - INTERVAL 1782 MINUTE,@seed_time - INTERVAL 1782 MINUTE),
  (X'01a2d609f18274c883debb6006af4e92',X'01a2d609edd577429fc65b0d484354fd','AGENCY','APPLICATION','借个会拍慢动作的手机录点球','想看看我助跑最后一步哪儿不对，六个球就够，带支架了','鼓楼','运动场器材室',NULL,@seed_time + INTERVAL 63 HOUR,@seed_time + INTERVAL 87 HOUR,'ONLINE',18,NULL,'从侧面拍清楚落脚和触球',0,'OPEN',@seed_time - INTERVAL 1964 MINUTE,@seed_time - INTERVAL 1964 MINUTE),
  (X'01a2d609f18375eab9654dbe01a65bc3',X'01a2d609edde715a9a8ade6de8934529','AGENCY','APPLICATION','周末羊山湖捞个搭子帮记鸟单','我举着望远镜没手写，说一个你记一个。不需要会认鸟，来了可以轮换','仙林','湖边木栈道入口',NULL,@seed_time + INTERVAL 99 HOUR,@seed_time + INTERVAL 123 HOUR,'FREE',NULL,NULL,'把看到的种类和数量记下来',0,'OPEN',@seed_time - INTERVAL 2093 MINUTE,@seed_time - INTERVAL 2093 MINUTE),
  (X'01a2d609f18574c5ab08ee011058e63a',X'01a2d609ede4737e980baaafac09c916','ERRAND','DIRECT_ACCEPT','仙林快印店拿星空明信片打样','第一次印全黑，重印了三张。麻烦拿白色信封那份，别跟人家的证件照搞混了','仙林','西门图文店','天文楼',@seed_time + INTERVAL 154 HOUR,@seed_time + INTERVAL 178 HOUR,'ONLINE',9,NULL,'三张都到就行',0,'OPEN',@seed_time - INTERVAL 2359 MINUTE,@seed_time - INTERVAL 2359 MINUTE);

INSERT INTO tasks(id,requester_id,category,matching_mode,title,description,campus,location,delivery_location,deadline,delivery_deadline,reward_type,reward_amount,reward_description,completion_standard,requires_proof,status,created_at,updated_at) VALUES
  (X'01a2d609f1a17217a877277b7ec996d0',X'01a2d609edda7784905a5fc48f0a0f1f','ERRAND','DIRECT_ACCEPT','四组团捎个快递，纸箱别扔','一双鞋，不沉。可能要退货，所以箱子也一起给我带回来，别在驿站拆了🙏','仙林','快递站','四组团门口',@seed_time + INTERVAL 12 HOUR,@seed_time + INTERVAL 14 HOUR,'ONLINE',4,NULL,'鞋盒和外箱一起交给我',0,'OPEN',@seed_time - INTERVAL 95 MINUTE,@seed_time - INTERVAL 95 MINUTE),
  (X'01a2d609f1a271c8943fe9b6a6549d58',X'01a2d609eddc728083fdc9a8a55948b4','AGENCY','APPLICATION','仙林找人帮搬宿舍，缺一位','四组团换楼，一张折叠桌和两个收纳箱。两边都在二楼，没电梯。我有平板车，主要是桌子上下楼要两个人抬。明晚七点左右，半小时能弄完','仙林','四组团楼下',NULL,@seed_time + INTERVAL 36 HOUR,@seed_time + INTERVAL 60 HOUR,'ONLINE',25,NULL,'帮我把桌子和两个箱子搬到新宿舍门口',0,'OPEN',@seed_time - INTERVAL 24 MINUTE,@seed_time - INTERVAL 24 MINUTE),
  (X'01a2d609f1a37490b53d2fff8f1ee9cf',X'01a2d609edcd72a3bdfa8bde4bbb63fa','ERRAND','DIRECT_ACCEPT','南园有小推车的来一下','出个24寸显示器，没原箱，想请人带车和我一起搬到南园门口。下楼我自己来。','鼓楼','南园宿舍区','南园门口',@seed_time + INTERVAL 14 HOUR,@seed_time + INTERVAL 17 HOUR,'ONLINE',8,NULL,'屏幕立着放，送到门口交给买家',0,'OPEN',@seed_time - INTERVAL 44 MINUTE,@seed_time - INTERVAL 44 MINUTE),
  (X'01a2d609f1a471758acfa0b3288fb490',X'01a2d609edeb70b1b5e5a682e61e16bd','AGENCY','APPLICATION','求扒一小段贝斯谱','跨年排练版前奏和网上的谱对不上，差不多十五秒，能帮我听一下根音吗？','浦口','浦口排练室',NULL,@seed_time + INTERVAL 40 HOUR,@seed_time + INTERVAL 72 HOUR,'OFFLINE',NULL,'请喝热奶茶','把前四小节的音名写给我，跟原曲合一遍',0,'OPEN',@seed_time - INTERVAL 58 MINUTE,@seed_time - INTERVAL 58 MINUTE),
  (X'01a2d609f1a672c18a7cdf71e1c5a4f1',X'01a2d609edec74b9bb90068f7afd5af8','ERRAND','DIRECT_ACCEPT','有从食堂回宿舍的吗','围巾忘凳子上了，问过阿姨说在一楼收银那，灰的带流苏。顺路的同学帮我带下','苏州','一楼收银台','宿舍区快递柜旁',@seed_time + INTERVAL 9 HOUR,@seed_time + INTERVAL 10 HOUR,'ONLINE',3,NULL,'围巾拿到就行',0,'OPEN',@seed_time - INTERVAL 78 MINUTE,@seed_time - INTERVAL 78 MINUTE),
  (X'01a2d609f1a77619859ee021fd8871f1',X'01a2d609eddd7055b5ecd0a6e057dffb','TUTORING','APPLICATION','用研实习一面，求模拟','20分钟左右，我有个访谈项目总是被追问样本怎么选的。最好是面过用研的朋友，能问尖锐点','鼓楼','鼓楼北大楼附近',NULL,@seed_time + INTERVAL 68 HOUR,@seed_time + INTERVAL 80 HOUR,'FREE',NULL,NULL,'模拟一次项目追问，指出我哪句没答到点上',0,'OPEN',@seed_time - INTERVAL 93 MINUTE,@seed_time - INTERVAL 93 MINUTE),
  (X'01a2d609f1a877ce9c01907c9b830029',X'01a2d609edd47098aad9111a56a9dbcf','AGENCY','DIRECT_ACCEPT','借个行李秤称一下20寸箱子','要给同学试箱子，顺便称个净重。家里的体重秤完全没反应，来回十分钟','仙林','四组团',NULL,@seed_time + INTERVAL 14 HOUR,@seed_time + INTERVAL 19 HOUR,'ONLINE',6,NULL,'当面称一次，告诉我空箱几公斤',0,'OPEN',@seed_time - INTERVAL 128 MINUTE,@seed_time - INTERVAL 128 MINUTE),
  (X'01a2d609f1a9727799511851c319d17f',X'01a2d609edee72fe9b4d9564a7f6437b','TUTORING','APPLICATION','焊盘掉了还能救吗','旧键盘左 shift 不灵，我自己换轴把铜皮带下来了。想找修过的同学教我看走线，有报废板可以练','苏州','创客空间',NULL,@seed_time + INTERVAL 27 HOUR,@seed_time + INTERVAL 55 HOUR,'ONLINE',16,NULL,'能在废板上找到同一路的测试点，通断量给我看',0,'OPEN',@seed_time - INTERVAL 146 MINUTE,@seed_time - INTERVAL 146 MINUTE),
  (X'01a2d609f1aa77699f6d11d060ec8a57',X'01a2d609edce714ba7ed95b0ef8a8f91','AGENCY','APPLICATION','借两件黑色学士服拍十分钟','补拍毕业照，有帽子就行，不用领子。身高一个160一个175。拍完当场还','仙林','二源广场',NULL,@seed_time + INTERVAL 32 HOUR,@seed_time + INTERVAL 54 HOUR,'ONLINE',20,NULL,'两件衣服和帽子借到，拍完双方点清',0,'OPEN',@seed_time - INTERVAL 173 MINUTE,@seed_time - INTERVAL 173 MINUTE),
  (X'01a2d609f1ab76078ba7ad47d3e207ce',X'01a2d609ede372e6ac944653ff12f19e','ERRAND','DIRECT_ACCEPT','帮我拿个团购袋到南园','买了麻薯和牛奶，已经付过了。两瓶奶是玻璃的，车筐装不下就别接啦','鼓楼','汉口路自提点','南园门口',@seed_time + INTERVAL 7 HOUR,@seed_time + INTERVAL 9 HOUR,'OFFLINE',NULL,'分你两颗麻薯','两瓶牛奶一盒麻薯，送到我下来接',0,'OPEN',@seed_time - INTERVAL 225 MINUTE,@seed_time - INTERVAL 225 MINUTE),
  (X'01a2d609f1ac7185b9ff971e60b9da2c',X'01a2d609edd27035bd0f9cedfe8713da','TUTORING','APPLICATION','高数换法语，有人互助吗','想考前一起自习两次，重点补积分和级数。我法语专业，可以帮你对口试、听写，时间再商量','仙林','杜厦讨论区',NULL,@seed_time + INTERVAL 43 HOUR,@seed_time + INTERVAL 67 HOUR,'FREE',NULL,NULL,'一起复习一次，一人半小时',0,'OPEN',@seed_time - INTERVAL 251 MINUTE,@seed_time - INTERVAL 251 MINUTE),
  (X'01a2d609f1ae7252bbc9cd5ef4c634d2',X'01a2d609eded710888559b5ce85556d8','ERRAND','DIRECT_ACCEPT','打印店取两本胶装的报告','两份都是蓝皮的，已付款。别拿成隔壁那摞白皮的哈','浦口','校门口图文店','浦口食堂门口',@seed_time + INTERVAL 18 HOUR,@seed_time + INTERVAL 21 HOUR,'ONLINE',5,NULL,'蓝皮报告两本交到手',0,'OPEN',@seed_time - INTERVAL 292 MINUTE,@seed_time - INTERVAL 292 MINUTE),
  (X'01a2d609f1af7594ab0234eaf32bf97a',X'01a2d609edd07742bfba8857867d0ebc','ERRAND','DIRECT_ACCEPT','下班太晚，能帮我取下改好的裤子吗','灰色牛仔裤改短三厘米，钱已经付了。我下班在门口等你','鼓楼','汉口路裁缝店','鼓楼医院旁地铁口',@seed_time + INTERVAL 15 HOUR,@seed_time + INTERVAL 19 HOUR,'ONLINE',7,NULL,'核对取衣联，带回一条裤子',0,'OPEN',@seed_time - INTERVAL 367 MINUTE,@seed_time - INTERVAL 367 MINUTE),
  (X'01a2d609f1b073af9bdd3acc82af429b',X'01a2d609ede172f2b802a75a384c9b3d','TUTORING','APPLICATION','循迹小车过弯就飞，求个懂 PID 的','电机方向刚改好，直线凑合，弯道直接飞出去了。只想学下怎么调参数，板子和代码都带来','仙林','电子楼',NULL,@seed_time + INTERVAL 16 HOUR,@seed_time + INTERVAL 35 HOUR,'ONLINE',12,NULL,'带我调一次，看懂串口里误差正负号',0,'OPEN',@seed_time - INTERVAL 10 MINUTE,@seed_time - INTERVAL 10 MINUTE),
  (X'01a2d609f1b172db90c817bd2027eea6',X'01a2d609ede57423bae1b63c8fef1fb5','AGENCY','APPLICATION','急求拍一段跑姿，30秒就够','朋友说我落地声音特别大，想看看自己怎么跑的。手机开慢动作就行，跑两圈','仙林','方肇周体育馆外',NULL,@seed_time + INTERVAL 21 HOUR,@seed_time + INTERVAL 34 HOUR,'ONLINE',15,NULL,'正侧面和后面各一段，能看到脚落地',1,'OPEN',@seed_time - INTERVAL 481 MINUTE,@seed_time - INTERVAL 481 MINUTE),
  (X'01a2d609f1b2731ba956a9d74f1c96a9',X'01a2d609ede2775fb28c6330238e32be','TUTORING','APPLICATION','想找上过教育统计的同学带我复习一次上机','期中之后缺了两次实验，SPSS用不熟。想拿教材的数据把导入、分组、t检验和导出表格从头过一遍，大概一小时。线上也行','仙林','仙林教学楼讨论区',NULL,@seed_time + INTERVAL 31 HOUR,@seed_time + INTERVAL 54 HOUR,'ONLINE',15,NULL,'我能自己跑完一份样例，读懂输出的表',0,'OPEN',@seed_time - INTERVAL 689 MINUTE,@seed_time - INTERVAL 689 MINUTE),
  (X'01a2d609f1b377928aba6ab883649e58',X'01a2d609edeb70b1b5e5a682e61e16bd','ERRAND','DIRECT_ACCEPT','顺路帮忙带根吉他背带','夹在琴包侧袋里，黑白格子那条。我先去搬箱子了','浦口','琴房值班台','小剧场后门',@seed_time + INTERVAL 48 HOUR,@seed_time + INTERVAL 51 HOUR,'FREE',NULL,NULL,'交给弹贝斯的就行',0,'OPEN',@seed_time - INTERVAL 713 MINUTE,@seed_time - INTERVAL 713 MINUTE),
  (X'01a2d609f1b474669320c3e8024357e6',X'01a2d609edec74b9bb90068f7afd5af8','AGENCY','DIRECT_ACCEPT','二手手环到手了，求借个充电器试试','小米手环8，插上没反应，想确定是线坏还是手环坏了。带过来试五分钟就好','苏州','苏州操场看台',NULL,@seed_time + INTERVAL 23 HOUR,@seed_time + INTERVAL 30 HOUR,'OFFLINE',NULL,'请喝咖啡','换一根正常的线试充，看是否亮屏',0,'OPEN',@seed_time - INTERVAL 816 MINUTE,@seed_time - INTERVAL 816 MINUTE),
  (X'01a2d609f1b57751adf08dd83930f562',X'01a2d609edee72fe9b4d9564a7f6437b','ERRAND','APPLICATION','有车筐的帮带一下球','一袋三个篮球，步行拿太费劲。不着急，明天训练前到就行','苏州','宿舍区','苏州篮球场',@seed_time + INTERVAL 16 HOUR,@seed_time + INTERVAL 22 HOUR,'ONLINE',10,NULL,'三个球都到，网袋也要',0,'OPEN',@seed_time - INTERVAL 911 MINUTE,@seed_time - INTERVAL 911 MINUTE),
  (X'01a2d609f1b67495baa0bdfaca4a1be7',X'01a2d609edd577429fc65b0d484354fd','TUTORING','APPLICATION','英文模拟法庭开场白，想练发音','稿子三分钟，几个词一直绊嘴，想找人听听。申请说一下你方便的时间吧','鼓楼','鼓楼图书馆外',NULL,@seed_time + INTERVAL 72 HOUR,@seed_time + INTERVAL 96 HOUR,'ONLINE',30,NULL,'完整练两次，把听不清的词圈出来',0,'OPEN',@seed_time - INTERVAL 990 MINUTE,@seed_time - INTERVAL 990 MINUTE),
  (X'01a2d609f1b7730f9642d29422ac872b',X'01a2d609eded710888559b5ce85556d8','TUTORING','APPLICATION','求教室内拍视频怎么去频闪','拍琴房那两盏灯画面上全是横条。手机和相机都有，拿哪台试都行','浦口','艺术楼琴房',NULL,@seed_time + INTERVAL 45 HOUR,@seed_time + INTERVAL 60 HOUR,'OFFLINE',NULL,'互拍一套证件照','教我调快门，录一段没有横纹的',0,'OPEN',@seed_time - INTERVAL 1120 MINUTE,@seed_time - INTERVAL 1120 MINUTE),
  (X'01a2d609f1b97133888d98eae4711a97',X'01a2d609edd673e8a202672e6bb973e3','AGENCY','APPLICATION','志愿者签到处缺一个人','换书摊开门前半小时，帮来的人找对应的班次，签名让本人签。','仙林','西连廊',NULL,@seed_time + INTERVAL 24 HOUR,@seed_time + INTERVAL 35 HOUR,'ONLINE',10,NULL,'按班次把签到表分好，交给下一班同学',0,'PENDING_REVIEW',@seed_time - INTERVAL 1460 MINUTE,@seed_time - INTERVAL 1460 MINUTE);

INSERT INTO tasks(id,requester_id,category,matching_mode,title,description,campus,location,delivery_location,deadline,delivery_deadline,reward_type,reward_amount,reward_description,completion_standard,requires_proof,status,created_at,updated_at) VALUES
  (X'01a2d609f1bf75c08e935b8dad03c3e3',X'01a2d609edec74b9bb90068f7afd5af8','AGENCY','APPLICATION','想借台 Windows 笔记本试一下答辩','课设演示在我电脑能开，助教电脑上最下面一排按钮点不到。想借一台14寸的现场试下不同缩放比例。不装软件，用Chrome打开就行，十分钟','苏州','西区教学楼',NULL,@seed_time + INTERVAL 18 HOUR,@seed_time + INTERVAL 31 HOUR,'ONLINE',8,NULL,'现场试一下缩放和投屏，拍下出问题的页面',0,'OPEN',@seed_time - INTERVAL 711 MINUTE,@seed_time - INTERVAL 711 MINUTE),
  (X'01a2d609f1c075c1ab61371d6b079277',X'01a2d609edde715a9a8ade6de8934529','AGENCY','APPLICATION','院刊周三送印，求帮忙校对两篇稿子','生科这期两篇加起来三千字左右，想找人帮忙过一遍错别字和英文名。今晚发word，明天中午之前回我就行','仙林','生命楼一楼',NULL,@seed_time + INTERVAL 11 HOUR,@seed_time + INTERVAL 15 HOUR,'FREE',NULL,NULL,'在原稿里用修订或批注标出来',0,'OPEN',@seed_time - INTERVAL 527 MINUTE,@seed_time - INTERVAL 527 MINUTE),
  (X'01a2d609f1c17133863e35b16e30b298',X'01a2d609edd9772b90eadd8dfd74d9fb','AGENCY','APPLICATION','周三读书会缺个人管投影和线上会议','数学楼，线下讲 Lean，有苏州的同学线上听。需要提前十分钟过来试麦，现场帮忙切下屏幕共享，整场大概一小时','仙林','数学楼讨论室',NULL,@seed_time + INTERVAL 30 HOUR,@seed_time + INTERVAL 39 HOUR,'ONLINE',16,NULL,'提前试投影和麦克风，会议结束把录屏发我',0,'OPEN',@seed_time - INTERVAL 207 MINUTE,@seed_time - INTERVAL 207 MINUTE),
  (X'01a2d609f1c37609bb24dfc03edc2e8f',X'01a2d609eded710888559b5ce85556d8','AGENCY','APPLICATION','求帮忙听写一小段英文','采访作业，有一段杂音太大了怎么也听不出来。半分钟左右，发你音频','浦口','艺术楼剪辑室',NULL,@seed_time + INTERVAL 20 HOUR,@seed_time + INTERVAL 28 HOUR,'ONLINE',8,NULL,'听清的部分打字发我就行',0,'OPEN',@seed_time - INTERVAL 102 MINUTE,@seed_time - INTERVAL 102 MINUTE),
  (X'01a2d609f1c477538d6e30db109a07f6',X'01a2d609ede172f2b802a75a384c9b3d','AGENCY','APPLICATION','电子楼求补焊一根电机线','小车摔了一下，一根线从电机的焊片上掉了。我这边没烙铁，想找有工具的同学帮忙焊回去。中午我带车来找你，十来分钟','仙林','电子楼北门',NULL,@seed_time + INTERVAL 16 HOUR,@seed_time + INTERVAL 24 HOUR,'ONLINE',12,NULL,'一根线焊回去，接上电池试下电机能转',0,'OPEN',@seed_time - INTERVAL 223 MINUTE,@seed_time - INTERVAL 223 MINUTE),
  (X'01a2d609f1c572669d9e8d23d753c6e9',X'01a2d609ede57423bae1b63c8fef1fb5','AGENCY','APPLICATION','找人互改简历','准备投寒假实习，商科方向。有空的交换看看？','仙林','三组团自习室',NULL,@seed_time + INTERVAL 17 HOUR,@seed_time + INTERVAL 26 HOUR,'FREE',NULL,NULL,'互相提点修改意见',0,'OPEN',@seed_time - INTERVAL 254 MINUTE,@seed_time - INTERVAL 254 MINUTE),
  (X'01a2d609f1c676bbbe589db30552fa38',X'01a2d609edd775b38f1747b47a948533','ERRAND','DIRECT_ACCEPT','东门到工程楼带个鼠标垫','跟同学收的，已经付过钱了。中午路过的帮忙带下','仙林','东门车棚','工程楼一楼',@seed_time + INTERVAL 12 HOUR,@seed_time + INTERVAL 14 HOUR,'ONLINE',5,NULL,'送到工程楼一楼',0,'OPEN',@seed_time - INTERVAL 78 MINUTE,@seed_time - INTERVAL 78 MINUTE),
  (X'01a2d609f1c770f38ec9bdc463787deb',X'01a2d609edeb70b1b5e5a682e61e16bd','TUTORING','APPLICATION','求教怎么对拍','贝斯自己录的，跟鼓对到第二段就开始飘。想请会用logic的同学教一下，设备我带','浦口','排练室',NULL,@seed_time + INTERVAL 30 HOUR,@seed_time + INTERVAL 50 HOUR,'ONLINE',18,NULL,'教我把第二段对齐',0,'OPEN',@seed_time - INTERVAL 456 MINUTE,@seed_time - INTERVAL 456 MINUTE),
  (X'01a2d609f1c873e68fc6a27b1d2e9e5b',X'01a2d609edd07742bfba8857867d0ebc','ERRAND','DIRECT_ACCEPT','南园带块kt板到图书馆','明天上午pre要用，60×90的，步行比较好拿','鼓楼','南园门口','鼓楼图书馆',@seed_time + INTERVAL 11 HOUR,@seed_time + INTERVAL 15 HOUR,'ONLINE',6,NULL,'送到鼓楼图书馆门口',0,'OPEN',@seed_time - INTERVAL 222 MINUTE,@seed_time - INTERVAL 222 MINUTE),
  (X'01a2d609f1c9758ba08343f9823b1827',X'01a2d609edee72fe9b4d9564a7f6437b','AGENCY','APPLICATION','学术人格比赛求安卓机试用','我们做了个拍笔记生成复习卡的小程序，苹果上能正常跑，安卓还没试过。想找人拿张随手写的便签跑一遍，不用传个人资料','苏州','西区教学楼',NULL,@seed_time + INTERVAL 9 HOUR,@seed_time + INTERVAL 15 HOUR,'FREE',NULL,NULL,'用相册选张图，截一下生成的卡片给我',0,'OPEN',@seed_time - INTERVAL 390 MINUTE,@seed_time - INTERVAL 390 MINUTE);

INSERT INTO tasks(id,requester_id,category,matching_mode,title,description,campus,location,delivery_location,deadline,delivery_deadline,reward_type,reward_amount,reward_description,completion_standard,requires_proof,status,created_at,updated_at) VALUES
  (X'01a2d609f1ca7506ac8db818c420acbf',X'01a2d609edd775b38f1747b47a948533','AGENCY','APPLICATION','借个懒人支架拍课设','夹手机的那种，得能俯拍。仙林我自己来取，用一下午就还','仙林','工程楼一楼',NULL,@seed_time + INTERVAL 15 HOUR,@seed_time + INTERVAL 22 HOUR,'FREE',NULL,NULL,'能夹在桌沿上，拍完当天还',0,'OPEN',@seed_time - INTERVAL 106 MINUTE,@seed_time - INTERVAL 106 MINUTE),
  (X'01a2d609f1cb77098b792b6a827254b4',X'01a2d609edeb70b1b5e5a682e61e16bd','AGENCY','APPLICATION','浦口求帮忙翻谱','排练缺个人，六页谱子，能看懂五线谱就行。大概半小时','浦口','浦口琴房',NULL,@seed_time + INTERVAL 40 HOUR,@seed_time + INTERVAL 49 HOUR,'OFFLINE',NULL,'排练结束请你喝杯热巧','跟着排两遍，帮我翻下谱',0,'OPEN',@seed_time - INTERVAL 390 MINUTE,@seed_time - INTERVAL 390 MINUTE),
  (X'01a2d609f1cd7284829200551a3a5601',X'01a2d609edce714ba7ed95b0ef8a8f91','AGENCY','APPLICATION','校报约访 做过机器人课设的同学看下','想找两三位同学聊一下这学期的课设，线上语音十几分钟，时间可以商量。发之前会给你看稿','仙林','校报编辑室',NULL,@seed_time + INTERVAL 21 HOUR,@seed_time + INTERVAL 37 HOUR,'FREE',NULL,NULL,'约好时间聊一会就行',0,'OPEN',@seed_time - INTERVAL 569 MINUTE,@seed_time - INTERVAL 569 MINUTE);

INSERT INTO tasks(id,requester_id,provider_id,category,matching_mode,title,description,campus,location,deadline,delivery_deadline,reward_type,reward_amount,reward_description,completion_standard,status,created_at,accepted_at,completed_at,cancelled_at,cancellation_reason,updated_at) VALUES
  (X'01a2d609f1867658a85831c27d6e3063',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edce714ba7ed95b0ef8a8f91','AGENCY','DIRECT_ACCEPT','翻拍四页老书给我做汇报','四本书都夹了纸条，只拍里面那两行手写的题词，下面署名别放进去','仙林','图书馆',@seed_time - INTERVAL 180 HOUR,@seed_time - INTERVAL 156 HOUR,'ONLINE',20,NULL,'四张原图，投到大屏还能看清','COMPLETED',@seed_time - INTERVAL 192 HOUR,@seed_time - INTERVAL 190 HOUR,@seed_time - INTERVAL 184 HOUR,NULL,NULL,@seed_time - INTERVAL 184 HOUR),
  (X'01a2d609f1877139b0e359425522f4fb',X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609edcb772e9ce66bd8403ac105','AGENCY','DIRECT_ACCEPT','借台苹果电脑试一下我们组的网站','全组都是Windows，老师平时用Safari。想在答辩前找个人帮点一遍登录和上传','仙林','计科楼',@seed_time - INTERVAL 270 HOUR,@seed_time - INTERVAL 246 HOUR,'FREE',NULL,NULL,'告诉我哪个页面没反应，截个图','COMPLETED',@seed_time - INTERVAL 282 HOUR,@seed_time - INTERVAL 280 HOUR,@seed_time - INTERVAL 274 HOUR,NULL,NULL,@seed_time - INTERVAL 274 HOUR),
  (X'01a2d609f188715ebd852c7d85bc7786',X'01a2d609edeb70b1b5e5a682e61e16bd',X'01a2d609eded710888559b5ce85556d8','AGENCY','DIRECT_ACCEPT','排练录音帮我听听曲序','节目单换过两次，现在我听前奏已经听晕了。帮对下哪两首顺序反了','浦口','艺术楼',@seed_time - INTERVAL 146 HOUR,@seed_time - INTERVAL 122 HOUR,'ONLINE',14,NULL,'对着节目单标一下曲名','COMPLETED',@seed_time - INTERVAL 158 HOUR,@seed_time - INTERVAL 156 HOUR,@seed_time - INTERVAL 150 HOUR,NULL,NULL,@seed_time - INTERVAL 150 HOUR),
  (X'01a2d609f18976a38bb61723f322ca9b',X'01a2d609edee72fe9b4d9564a7f6437b',X'01a2d609edec74b9bb90068f7afd5af8','AGENCY','DIRECT_ACCEPT','苏州求带游标卡尺来量两个孔','准备打个转接件，不敢拿直尺估。量个孔径跟中心距，十分钟','苏州','创客空间',@seed_time - INTERVAL 200 HOUR,@seed_time - INTERVAL 176 HOUR,'ONLINE',16,NULL,'记下两个数给我','COMPLETED',@seed_time - INTERVAL 212 HOUR,@seed_time - INTERVAL 210 HOUR,@seed_time - INTERVAL 204 HOUR,NULL,NULL,@seed_time - INTERVAL 204 HOUR),
  (X'01a2d609f18a73d999c285537143d249',X'01a2d609edce714ba7ed95b0ef8a8f91',X'01a2d609edd37214b8d062bfb14b5198','AGENCY','DIRECT_ACCEPT','借辆自行车跟拍最后一圈','想拍朋友冲线，能不能骑慢点帮我从场边跟过去，我站终点拍正面','仙林','田径场外圈',@seed_time - INTERVAL 309 HOUR,@seed_time - INTERVAL 285 HOUR,'ONLINE',18,NULL,'留一段侧面的连续视频','COMPLETED',@seed_time - INTERVAL 321 HOUR,@seed_time - INTERVAL 319 HOUR,@seed_time - INTERVAL 313 HOUR,NULL,NULL,@seed_time - INTERVAL 313 HOUR),
  (X'01a2d609f18b76189bf2d4c21c356b61',X'01a2d609edd37214b8d062bfb14b5198',X'01a2d609edcc71aeb9ad416de5ad5f67','AGENCY','DIRECT_ACCEPT','车灯没电了，借根线试试','找不到原配线，有人手里有老款安卓线吗。先试一下是不是灯坏了','仙林','东门车棚',@seed_time - INTERVAL 448 HOUR,@seed_time - INTERVAL 424 HOUR,'OFFLINE',NULL,'一杯热可可。','插上看看指示灯亮不亮','COMPLETED',@seed_time - INTERVAL 460 HOUR,@seed_time - INTERVAL 458 HOUR,@seed_time - INTERVAL 452 HOUR,NULL,NULL,@seed_time - INTERVAL 452 HOUR),
  (X'01a2d609f18d75f0ab52b9a902fd3db4',X'01a2d609edcd72a3bdfa8bde4bbb63fa',X'01a2d609ede07077b1faed0636794008','AGENCY','DIRECT_ACCEPT','英语展示帮我录一遍','想看下我讲的时候是不是老低头，站在教室最后拍就行','鼓楼','鼓楼报告厅',@seed_time - INTERVAL 147 HOUR,@seed_time - INTERVAL 123 HOUR,'ONLINE',15,NULL,'从上台拍到最后一页','COMPLETED',@seed_time - INTERVAL 159 HOUR,@seed_time - INTERVAL 157 HOUR,@seed_time - INTERVAL 151 HOUR,NULL,NULL,@seed_time - INTERVAL 151 HOUR),
  (X'01a2d609f18e7053a0529a3934b840a2',X'01a2d609edd47098aad9111a56a9dbcf',X'01a2d609edcb772e9ce66bd8403ac105','AGENCY','DIRECT_ACCEPT','四六级收音机借我试十分钟','刚收了二手的不太放心，找个有正常机器的在同一个地方试音','仙林','四组团',@seed_time - INTERVAL 238 HOUR,@seed_time - INTERVAL 214 HOUR,'ONLINE',12,NULL,'比一下能不能收到同一个台','COMPLETED',@seed_time - INTERVAL 250 HOUR,@seed_time - INTERVAL 248 HOUR,@seed_time - INTERVAL 242 HOUR,NULL,NULL,@seed_time - INTERVAL 242 HOUR),
  (X'01a2d609f18f7614a91b4c70582d9105',X'01a2d609ede172f2b802a75a384c9b3d',X'01a2d609edd775b38f1747b47a948533','AGENCY','DIRECT_ACCEPT','有没有拔轴器，帮忙看看空格旁这几颗','借室友的键盘有两个键按下去回不来。怕掰断不敢拔，有人会拆吗','仙林','电子楼',@seed_time - INTERVAL 79 HOUR,@seed_time - INTERVAL 55 HOUR,'ONLINE',19,NULL,'试试这四颗能不能正常回弹','COMPLETED',@seed_time - INTERVAL 91 HOUR,@seed_time - INTERVAL 89 HOUR,@seed_time - INTERVAL 83 HOUR,NULL,NULL,@seed_time - INTERVAL 83 HOUR),
  (X'01a2d609f190713f891567d474210cbe',X'01a2d609edd673e8a202672e6bb973e3',X'01a2d609edd47098aad9111a56a9dbcf','AGENCY','DIRECT_ACCEPT','一起把捐的教材按版次挑一下','给下届同学的书，新旧版封面长一样。翻一下版权页，旧版单放','仙林','西连廊',@seed_time - INTERVAL 62 HOUR,@seed_time - INTERVAL 38 HOUR,'FREE',NULL,NULL,'告诉我新版还剩几本','COMPLETED',@seed_time - INTERVAL 74 HOUR,@seed_time - INTERVAL 72 HOUR,@seed_time - INTERVAL 66 HOUR,NULL,NULL,@seed_time - INTERVAL 66 HOUR),
  (X'01a2d609f19177798d6c007b6693134a',X'01a2d609eded710888559b5ce85556d8',X'01a2d609edeb70b1b5e5a682e61e16bd','AGENCY','DIRECT_ACCEPT','浦口帮忙听个食堂采访','剪到一半没感觉了，想找个人标下哪儿停顿特别长','浦口','学生食堂',@seed_time - INTERVAL 241 HOUR,@seed_time - INTERVAL 217 HOUR,'ONLINE',22,NULL,'发几个时间点就行','COMPLETED',@seed_time - INTERVAL 253 HOUR,@seed_time - INTERVAL 251 HOUR,@seed_time - INTERVAL 245 HOUR,NULL,NULL,@seed_time - INTERVAL 245 HOUR),
  (X'01a2d609f19275419f8e4b699d169203',X'01a2d609edec74b9bb90068f7afd5af8',X'01a2d609edee72fe9b4d9564a7f6437b','AGENCY','DIRECT_ACCEPT','想找人帮拍个冲线视频','和同门约了跑完摆个姿势，求在终点帮我拍十几秒竖屏','苏州','西区操场',@seed_time - INTERVAL 522 HOUR,@seed_time - INTERVAL 498 HOUR,'ONLINE',8,NULL,'拍到我们一起过线','COMPLETED',@seed_time - INTERVAL 534 HOUR,@seed_time - INTERVAL 532 HOUR,@seed_time - INTERVAL 526 HOUR,NULL,NULL,@seed_time - INTERVAL 526 HOUR),
  (X'01a2d609f19371dfa9132832149cd334',X'01a2d609eddc728083fdc9a8a55948b4',X'01a2d609edcc71aeb9ad416de5ad5f67','TUTORING','DIRECT_ACCEPT','帮我看看电脑为啥刚开机内存就满了','还没开训练就占了快九成了，想学下怎么查哪个进程有问题','仙林','计算机楼',@seed_time - INTERVAL 120 HOUR,@seed_time - INTERVAL 96 HOUR,'ONLINE',25,NULL,'找到最吃内存的程序给我看','COMPLETED',@seed_time - INTERVAL 132 HOUR,@seed_time - INTERVAL 130 HOUR,@seed_time - INTERVAL 124 HOUR,NULL,NULL,@seed_time - INTERVAL 124 HOUR),
  (X'01a2d609f194762ebd613c1bd6e1beb3',X'01a2d609eddd7055b5ecd0a6e057dffb',X'01a2d609edcd72a3bdfa8bde4bbb63fa','AGENCY','DIRECT_ACCEPT','帮我理一下访谈录音的顺序','从录音笔拷出来文件名重了，按开始时间看一下中间有没有跳号','鼓楼','社区活动室',@seed_time - INTERVAL 193 HOUR,@seed_time - INTERVAL 169 HOUR,'ONLINE',10,NULL,'发个按时间排好的编号表','COMPLETED',@seed_time - INTERVAL 205 HOUR,@seed_time - INTERVAL 203 HOUR,@seed_time - INTERVAL 197 HOUR,NULL,NULL,@seed_time - INTERVAL 197 HOUR),
  (X'01a2d609f19670dfa68d6f81b3f02527',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edd673e8a202672e6bb973e3','AGENCY','DIRECT_ACCEPT','借充电宝十分钟，手机自动关机了','要扫借书码，苹果老口，充到能开机就行。人就在门口','仙林','杜厦门口',@seed_time - INTERVAL 14 HOUR,@seed_time + INTERVAL 10 HOUR,'ONLINE',10,NULL,'借完书当面还','COMPLETED',@seed_time - INTERVAL 26 HOUR,@seed_time - INTERVAL 24 HOUR,@seed_time - INTERVAL 18 HOUR,NULL,NULL,@seed_time - INTERVAL 18 HOUR),
  (X'01a2d609f197717caa1c9d3786bafdc8',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edd37214b8d062bfb14b5198','AGENCY','DIRECT_ACCEPT','帮还一下借的露营车','箱子轮子掉了，刚借来拖东西。现在东西卸完了我还得去打印，找个人把车推回去','仙林','杜厦门口',@seed_time - INTERVAL 6 HOUR,@seed_time + INTERVAL 18 HOUR,'ONLINE',12,NULL,'还给东门租车点，拍下退还凭条','IN_PROGRESS',@seed_time - INTERVAL 18 HOUR,@seed_time - INTERVAL 16 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 3 HOUR),
  (X'01a2d609f19871f08a21706c5a0b2607',X'01a2d609edce714ba7ed95b0ef8a8f91',X'01a2d609edcc71aeb9ad416de5ad5f67','AGENCY','DIRECT_ACCEPT','救急 借个C口转HDMI','晚会排练教室只有一根HDMI线，电脑没这个口，借一节课就还','仙林','编辑室',@seed_time - INTERVAL 55 HOUR,@seed_time - INTERVAL 31 HOUR,'ONLINE',18,NULL,'接上能投屏','CANCELLED',@seed_time - INTERVAL 67 HOUR,@seed_time - INTERVAL 65 HOUR,NULL,@seed_time - INTERVAL 55 HOUR,'MUTUAL_RELEASE',@seed_time - INTERVAL 55 HOUR),
  (X'01a2d609f19977d09d1e0aa19e53e8fe',X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609eddc728083fdc9a8a55948b4','AGENCY','DIRECT_ACCEPT','课设网页帮测一轮手机适配','我们仨手机屏幕都大，想借台小屏看看下面的提交按钮会不会挡住。报下型号和浏览器','仙林','计科楼',@seed_time - INTERVAL 17 HOUR,@seed_time + INTERVAL 19 HOUR,'ONLINE',16,NULL,'写清型号、浏览器和提交按钮能否点到','IN_PROGRESS',@seed_time - INTERVAL 29 HOUR,@seed_time - INTERVAL 27 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 5 HOUR),
  (X'01a2d609f19a72c480a1695d4854bf52',X'01a2d609edeb70b1b5e5a682e61e16bd',X'01a2d609eded710888559b5ce85556d8','AGENCY','DIRECT_ACCEPT','浦口排练前帮试五个话筒','上次唱到一半没声了，打开挨个说两句，没电的记下几号','浦口','艺术楼',@seed_time - INTERVAL 34 HOUR,@seed_time + INTERVAL 20 HOUR,'ONLINE',12,NULL,'回我哪些能用，哪些该换电池','PENDING_CONFIRMATION',@seed_time - INTERVAL 46 HOUR,@seed_time - INTERVAL 44 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 2 HOUR),
  (X'01a2d609f19b77beab457b320393c0ea',X'01a2d609edee72fe9b4d9564a7f6437b',X'01a2d609edec74b9bb90068f7afd5af8','AGENCY','DIRECT_ACCEPT','学术人格比赛求试用，想找个完全没看过原型的','刚赶了一版出来。拿手机按自己习惯点，卡在哪里直接说，别听我解释。大概五分钟','苏州','公共教学楼',@seed_time - INTERVAL 22 HOUR,@seed_time + INTERVAL 34 HOUR,'ONLINE',10,NULL,'告诉我能不能看到结果页，哪一步最容易卡','IN_PROGRESS',@seed_time - INTERVAL 34 HOUR,@seed_time - INTERVAL 32 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 6 HOUR),
  (X'01a2d609f19c715ba254b5a7e86dc44a',X'01a2d609ede07077b1faed0636794008',X'01a2d609edcd72a3bdfa8bde4bbb63fa','AGENCY','DIRECT_ACCEPT','建筑馆求借直尺量一下灰板','店里说有三种厚度，想知道哪种能卡进模型槽里，剩的那片我放门口了','鼓楼','建筑馆',@seed_time - INTERVAL 27 HOUR,@seed_time - INTERVAL 3 HOUR,'ONLINE',12,NULL,'帮我试出能卡住的那种厚度','IN_PROGRESS',@seed_time - INTERVAL 39 HOUR,@seed_time - INTERVAL 37 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 37 HOUR),
  (X'01a2d609f19e772881b751023dbcb0a6',X'01a2d609eded710888559b5ce85556d8',NULL,'AGENCY','DIRECT_ACCEPT','浦口蹲个人帮我拍个吃播开头','露脸的部分我自己来，缺个在对面帮忙拿手机的，拍两口就结束','浦口','学生食堂',@seed_time - INTERVAL 59 HOUR,@seed_time - INTERVAL 35 HOUR,'ONLINE',8,NULL,'横屏拍个开头给我','CANCELLED',@seed_time - INTERVAL 71 HOUR,NULL,NULL,@seed_time - INTERVAL 59 HOUR,'RECRUITMENT_TIMEOUT',@seed_time - INTERVAL 59 HOUR),
  (X'01a2d609f19f72de91f9c35c81e9b7af',X'01a2d609edd673e8a202672e6bb973e3',X'01a2d609edcb772e9ce66bd8403ac105','AGENCY','DIRECT_ACCEPT','包饺子想借厨房秤试下馅够不够','买了两袋馅，想知道每个大概包几克才够分。借个厨房秤帮我称一轮','仙林','学生活动中心',@seed_time - INTERVAL 11 HOUR,@seed_time + INTERVAL 13 HOUR,'FREE',NULL,NULL,'称十个饺子用掉的馅，报个总重','IN_PROGRESS',@seed_time - INTERVAL 23 HOUR,@seed_time - INTERVAL 21 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 8 HOUR),
  (X'01a2d609f1a072328241408d1eb3906b',X'01a2d609edd37214b8d062bfb14b5198',X'01a2d609edd775b38f1747b47a948533','AGENCY','DIRECT_ACCEPT','打气筒漏气了帮我换根管子','接口裂了，网上买的软管刚到，我手上没合适的扳手，求带一把','仙林','车棚',@seed_time - INTERVAL 33 HOUR,@seed_time + INTERVAL 15 HOUR,'ONLINE',14,NULL,'换上试试能不能打进去','IN_PROGRESS',@seed_time - INTERVAL 45 HOUR,@seed_time - INTERVAL 43 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 14 HOUR);

INSERT INTO tasks(id,requester_id,provider_id,category,matching_mode,title,description,campus,location,deadline,delivery_deadline,
                  reward_type,reward_amount,completion_standard,status,created_at,accepted_at,completed_at,cancelled_at,cancellation_reason,updated_at) VALUES
  (X'01a2d609f1ba7420bad6913ed7236e93',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edcc71aeb9ad416de5ad5f67','TUTORING','APPLICATION','数据库期末复习求带一小时','前半学期的SQL还行，后面事务和调度那两章跟不上了。想找学过的同学带我把笔记理一遍，再做两道题。我带教材和错题本','仙林','杜厦三楼讨论区',@seed_time - INTERVAL 39 HOUR,@seed_time - INTERVAL 22 HOUR,'ONLINE',12,'一起复习事务隔离和并发调度，做完两道练习','COMPLETED',@seed_time - INTERVAL 49 HOUR,@seed_time - INTERVAL 45 HOUR,@seed_time - INTERVAL 30 HOUR,NULL,NULL,@seed_time - INTERVAL 30 HOUR),
  (X'01a2d609f1bb735fb23d2194ea450841',X'01a2d609edd47098aad9111a56a9dbcf',NULL,'AGENCY','APPLICATION','帮忙把一箱教材从四组团搬下楼','考完想把这些书一起寄回家，太沉了可以分两趟。','仙林','四组团宿舍门口',@seed_time - INTERVAL 22 HOUR,@seed_time - INTERVAL 19 HOUR,
   'ONLINE',10,'连箱子一起搬到楼下。','CANCELLED',@seed_time - INTERVAL 41 HOUR,NULL,NULL,@seed_time - INTERVAL 29 HOUR,'REQUESTER_CANCELLED',@seed_time - INTERVAL 29 HOUR),
  (X'01a2d609f1bc7575a792841cd4bb24a6',X'01a2d609edec74b9bb90068f7afd5af8',X'01a2d609edee72fe9b4d9564a7f6437b','AGENCY','DIRECT_ACCEPT','找个会骑车的陪我试下二手山地车','在车棚见，帮我看下刹车和变速，再决定买不买。','苏州','宿舍区车棚',@seed_time - INTERVAL 71 HOUR,@seed_time - INTERVAL 66 HOUR,
   'ONLINE',15,'试骑一圈，告诉我车况。','CANCELLED',@seed_time - INTERVAL 90 HOUR,@seed_time - INTERVAL 87 HOUR,NULL,@seed_time - INTERVAL 61 HOUR,'NO_FAULT_RELEASE',@seed_time - INTERVAL 61 HOUR),
  (X'01a2d609f1bd746fb5413d91ff37926b',X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609edcb772e9ce66bd8403ac105','AGENCY','DIRECT_ACCEPT','帮忙试一下教室的投影转接头','这次换了教室，麻烦把电脑接上放一页幻灯片，确认后排能看见。','仙林','教学楼一楼',@seed_time - INTERVAL 17 HOUR,@seed_time + INTERVAL 16 HOUR,
   'FREE',NULL,'报一下试的教室号和投屏结果。','IN_PROGRESS',@seed_time - INTERVAL 23 HOUR,@seed_time - INTERVAL 19 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 8 HOUR),
  (X'01a2d609f1be7163b313aa30dde5b1d2',X'01a2d609edeb70b1b5e5a682e61e16bd',X'01a2d609eded710888559b5ce85556d8','AGENCY','DIRECT_ACCEPT','排练室帮忙录一遍和声','两个人声分轨录，录音机在我这，给你留好。','浦口','排练室',@seed_time - INTERVAL 9 HOUR,@seed_time + INTERVAL 8 HOUR,
   'ONLINE',18,'主唱和和声各一轨，分别留五秒底噪。','DISPUTED',@seed_time - INTERVAL 25 HOUR,@seed_time - INTERVAL 22 HOUR,NULL,NULL,NULL,@seed_time - INTERVAL 5 HOUR);

INSERT INTO task_drafts(id,requester_id,category,matching_mode,title,description,campus,location) VALUES
  (X'01a2d609f130752198b81a9e45275def',X'01a2d609edcf755993a4f174eb820003','AGENCY','APPLICATION','收个能带进考场的计算器','先问下助教能不能用这个型号','仙林','物理楼'),
  (X'01a2d609f13172349d1803b935a782bb',X'01a2d609edcb772e9ce66bd8403ac105','ERRAND','DIRECT_ACCEPT','求捎一份开卷笔记','还差两页没排完，印好再发','仙林','杜厦打印区');

INSERT INTO task_drafts(id,requester_id,category,matching_mode,title,description,campus,location) VALUES
  (X'01a2d609f132734d8709de1c8c00d25a',X'01a2d609edcc71aeb9ad416de5ad5f67','AGENCY','APPLICATION','借一套内六角装椅子','先翻一下宿舍柜子','仙林','四组团'),
  (X'01a2d609f133716dbab41477ce37e4f6',X'01a2d609edeb70b1b5e5a682e61e16bd','AGENCY','APPLICATION','借个变调夹','下次排练问问谁有多的','浦口','排练厅'),
  (X'01a2d609f13473f3bb57fcfc67859108',X'01a2d609edee72fe9b4d9564a7f6437b','AGENCY','APPLICATION','学术人格录屏找个配音','等入围结果再说，普通话就行','苏州','西区'),
  (X'01a2d609f135713e86c7c78c4f9b5a91',X'01a2d609edcb772e9ce66bd8403ac105','AGENCY','APPLICATION','帮称一下行李箱','实习的电脑带不带还没定','仙林','宿舍楼下'),
  (X'01a2d609f13672cf9d8d7f7016815195',X'01a2d609edce714ba7ed95b0ef8a8f91','AGENCY','APPLICATION','约一组冬日毕业照','看下周天气再约','仙林','二源广场');

INSERT INTO task_drafts(id,requester_id,category,matching_mode,title,description,campus,location,created_at,updated_at) VALUES
  (X'01a2d609f13874a99572c7dcd8888258',X'01a2d609edcb772e9ce66bd8403ac105','ERRAND','DIRECT_ACCEPT','带个登机箱到四组团','等卖家说下几点在，我这边还有两节课。','仙林','杜厦门口',@seed_time - INTERVAL 4 HOUR,@seed_time - INTERVAL 3 HOUR),
  (X'01a2d609f13977fc94a9f716e6b50b25',X'01a2d609eddc728083fdc9a8a55948b4','TUTORING','APPLICATION','组会前找个听众','怕大家听到一半就不知道我在说啥了，想先试讲一遍。','仙林',NULL,@seed_time - INTERVAL 9 MINUTE,@seed_time - INTERVAL 7 MINUTE),
  (X'01a2d609f13a726c8b2137799234fa6e',X'01a2d609edec74b9bb90068f7afd5af8','ERRAND','DIRECT_ACCEPT','帮取两份打印好的简历',NULL,'苏州',NULL,@seed_time - INTERVAL 27 HOUR,@seed_time - INTERVAL 22 HOUR);

INSERT INTO task_applications(id,task_id,applicant_id,message,status,created_at,handled_at) VALUES
  (X'01a2d609f1ce727d96eabfb7b257ba41',X'01a2d609f13c7063a31e5d6b7240ae13',X'01a2d609edcd72a3bdfa8bde4bbb63fa','我也要去办场地报销，顺手的事','ACCEPTED',@seed_time - INTERVAL 71 HOUR,@seed_time - INTERVAL 70 HOUR),
  (X'01a2d609f1cf75068d24af957a09adca',X'01a2d609f13e7107957582b9881e0aa3',X'01a2d609edcf755993a4f174eb820003','有车筐，刚好路过印店','ACCEPTED',@seed_time - INTERVAL 127 HOUR,@seed_time - INTERVAL 126 HOUR),
  (X'01a2d609f1d076bc8b2e28092fb1b2d7',X'01a2d609f142728ea2480c8036347fe7',X'01a2d609ede07077b1faed0636794008','建筑系天天跟缩印打交道，带电脑我教你','PENDING',@seed_time - INTERVAL 8 HOUR,NULL),
  (X'01a2d609f1d172169b3c9ace109c9cc5',X'01a2d609f142728ea2480c8036347fe7',X'01a2d609edce714ba7ed95b0ef8a8f91','去年开卷自己排过两页，我那份也带来对比一下','PENDING',@seed_time - INTERVAL 3 HOUR,NULL),
  (X'01a2d609f1d273b9996f475a2549616d',X'01a2d609f142728ea2480c8036347fe7',X'01a2d609edd47098aad9111a56a9dbcf','抱歉晚上改成随堂考了，赶不过去','WITHDRAWN',@seed_time - INTERVAL 9 HOUR,@seed_time - INTERVAL 5 HOUR),
  (X'01a2d609f1d3712c811243662a598e98',X'01a2d609f147721d96f752ce6f156c72',X'01a2d609edcc71aeb9ad416de5ad5f67','有一根传过照片的，晚点带过去','PENDING',@seed_time - INTERVAL 3 HOUR,NULL);

INSERT INTO task_applications(id,task_id,applicant_id,message,status,created_at) VALUES
  (X'01a2d609f1d477dc95d8195901c9cb65',X'01a2d609f16d748785aea613c65e4fc8',X'01a2d609edee72fe9b4d9564a7f6437b','我也在苏州，要不要一起把上机那套过一下？','PENDING',@seed_time - INTERVAL 22 MINUTE),
  (X'01a2d609f1d5714f8abb2a25b32e7e9b',X'01a2d609f17070498d85e545fa5e0801',X'01a2d609edde715a9a8ade6de8934529','有70-200，能站篮架后面拍不','PENDING',@seed_time - INTERVAL 101 MINUTE),
  (X'01a2d609f1d7714eb43c2d5c0a2821b9',X'01a2d609f17070498d85e545fa5e0801',X'01a2d609edd37214b8d062bfb14b5198','能当场拷卡，你带个读卡器吧','PENDING',@seed_time - INTERVAL 77 MINUTE),
  (X'01a2d609f1d877a197501c892bff555e',X'01a2d609f17070498d85e545fa5e0801',X'01a2d609edcb772e9ce66bd8403ac105','我有微单和长焦，能拍最后半小时','PENDING',@seed_time - INTERVAL 32 MINUTE),
  (X'01a2d609f1d972ec82569ec7c05e2c26',X'01a2d609f17270369af5c5a93521b031',X'01a2d609edcb772e9ce66bd8403ac105','我拍过一箱，找张白纸垫着试试','PENDING',@seed_time - INTERVAL 192 MINUTE),
  (X'01a2d609f1da779a99c1132cefde15bd',X'01a2d609f17476a4b9d9e2e9f9b21972',X'01a2d609edeb70b1b5e5a682e61e16bd','我正好还没吃饭哈哈','PENDING',@seed_time - INTERVAL 77 MINUTE),
  (X'01a2d609f1db7000a6770b33701cb672',X'01a2d609f1767761842c2abcc56a24f4',X'01a2d609eddc728083fdc9a8a55948b4','我以前也有这个问题，能帮你从侧面拍一小段慢动作。','PENDING',@seed_time - INTERVAL 188 MINUTE),
  (X'01a2d609f1dc730ca3b5f6aa1153b172',X'01a2d609f17770f1942779acaa5218d9',X'01a2d609edd876888ebb8fe101ee7786','我下午在隔壁教室，可以过去。','PENDING',@seed_time - INTERVAL 90 MINUTE),
  (X'01a2d609f1dd70d8b2ab59e9e38a4fc5',X'01a2d609f17770f1942779acaa5218d9',X'01a2d609edcd72a3bdfa8bde4bbb63fa','上次给商品展示补过光，我还有一块小反光板。','PENDING',@seed_time - INTERVAL 76 MINUTE),
  (X'01a2d609f1de72c68b8e53bce8fd4a81',X'01a2d609f17974c18b8db7266d2ebd7d',X'01a2d609eded710888559b5ce85556d8','我带一副监听耳机来，可以对照你的试。','PENDING',@seed_time - INTERVAL 188 MINUTE),
  (X'01a2d609f1e0771c9194127fae846e06',X'01a2d609f17c7323ac730d1be17c41af',X'01a2d609edcf755993a4f174eb820003','有一块能按分圈的表，我帮你们记。','PENDING',@seed_time - INTERVAL 560 MINUTE),
  (X'01a2d609f1e1736a930e73aa532ff5e3',X'01a2d609f17e74e0a7507ff358c5adb9',X'01a2d609edee72fe9b4d9564a7f6437b','六分半没问题，明早就行','PENDING',@seed_time - INTERVAL 730 MINUTE),
  (X'01a2d609f1e2779992001d0c26ba65af',X'01a2d609f17f744cbd60c4cfc7ee4c7b',X'01a2d609edd37214b8d062bfb14b5198','车筐正好能放两捆书，我还带一条松紧带。','PENDING',@seed_time - INTERVAL 155 MINUTE),
  (X'01a2d609f1e3726885bf89cafa48def5',X'01a2d609f18075d4b4b16f115e536f46',X'01a2d609edd07742bfba8857867d0ebc','那边上午有合唱团，我下午陪你去听一下。','PENDING',@seed_time - INTERVAL 900 MINUTE),
  (X'01a2d609f1e471599245b2f988a34ae7',X'01a2d609f18274c883debb6006af4e92',X'01a2d609eddd7055b5ecd0a6e057dffb','我手机能拍240帧，能借到小架子','PENDING',@seed_time - INTERVAL 690 MINUTE),
  (X'01a2d609f1e57116bedb056526859f0e',X'01a2d609f18375eab9654dbe01a65bc3',X'01a2d609edd673e8a202672e6bb973e3','我平时也从木栈道散步过去，想跟着认认鸟。','PENDING',@seed_time - INTERVAL 389 MINUTE);

INSERT INTO task_applications(id,task_id,applicant_id,message,status,created_at) VALUES
  (X'01a2d609f1e67048b3a3bc56932d9ac0',X'01a2d609f1a271c8943fe9b6a6549d58',X'01a2d609edcc71aeb9ad416de5ad5f67','明晚七点没问题，我在四组团','PENDING',@seed_time - INTERVAL 17 MINUTE),
  (X'01a2d609f1e771c7911185904e4b625e',X'01a2d609f1a271c8943fe9b6a6549d58',X'01a2d609edd9772b90eadd8dfd74d9fb','七点半到行嘛？我下课过来','PENDING',@seed_time - INTERVAL 7 MINUTE),
  (X'01a2d609f1e877d59269007c73eaa828',X'01a2d609f1a471758acfa0b3288fb490',X'01a2d609eded710888559b5ce85556d8','会一点钢琴，可以先发我听下嘛','PENDING',@seed_time - INTERVAL 35 MINUTE),
  (X'01a2d609f1ea728aa161066c57a83d93',X'01a2d609f1a77619859ee021fd8871f1',X'01a2d609edcd72a3bdfa8bde4bbb63fa','实习做过一个月用研，明天下午三点以后都可以。','PENDING',@seed_time - INTERVAL 71 MINUTE),
  (X'01a2d609f1eb72b0885a03c18aba99b4',X'01a2d609f1a9727799511851c319d17f',X'01a2d609edec74b9bb90068f7afd5af8','之前修过自己的68键，晚上跑完步来找你','PENDING',@seed_time - INTERVAL 110 MINUTE),
  (X'01a2d609f1ec736fb30ea38e4ac28bd1',X'01a2d609f1aa77699f6d11d060ec8a57',X'01a2d609edcb772e9ce66bd8403ac105','我这有两套，都是165的，你要不要先试一下？','PENDING',@seed_time - INTERVAL 97 MINUTE),
  (X'01a2d609f1ed7727a9cc2f2b306ed13b',X'01a2d609f1aa77699f6d11d060ec8a57',X'01a2d609edd673e8a202672e6bb973e3','衣服有，帽子得问下室友。','PENDING',@seed_time - INTERVAL 95 MINUTE),
  (X'01a2d609f1ee76e9870258047f798fb6',X'01a2d609f1ac7185b9ff971e60b9da2c',X'01a2d609edd9772b90eadd8dfd74d9fb','明晚能来，正好我二外选的法语','PENDING',@seed_time - INTERVAL 141 MINUTE),
  (X'01a2d609f1ef71d587fba92a1493ec27',X'01a2d609f1b172db90c817bd2027eea6',X'01a2d609edce714ba7ed95b0ef8a8f91','我有240帧的手机，几点开跑？','PENDING',@seed_time - INTERVAL 381 MINUTE),
  (X'01a2d609f1f07494868393e683ff04a3',X'01a2d609f1b2731ba956a9d74f1c96a9',X'01a2d609eddd7055b5ecd0a6e057dffb','社统刚考完，可以线上带着做一遍','PENDING',@seed_time - INTERVAL 417 MINUTE),
  (X'01a2d609f1f176779bda9e9e81f1972c',X'01a2d609f1b57751adf08dd83930f562',X'01a2d609edec74b9bb90068f7afd5af8','我有车但筐装不下三个，能分两趟吗','PENDING',@seed_time - INTERVAL 613 MINUTE),
  (X'01a2d609f1f276fabec5505248c24a7f',X'01a2d609f1b67495baa0bdfaca4a1be7',X'01a2d609edd07742bfba8857867d0ebc','周三六点我刚好在隔壁，下课就来。','PENDING',@seed_time - INTERVAL 409 MINUTE),
  (X'01a2d609f1f475c4a9802f2e5d9a52fa',X'01a2d609f1b67495baa0bdfaca4a1be7',X'01a2d609ede372e6ac944653ff12f19e','周五午休？以前参加过英文辩论','PENDING',@seed_time - INTERVAL 311 MINUTE),
  (X'01a2d609f1f572679784607c3e370dbf',X'01a2d609f1b7730f9642d29422ac872b',X'01a2d609edeb70b1b5e5a682e61e16bd','我自己那台调过，晚上排练前过来吧','PENDING',@seed_time - INTERVAL 710 MINUTE);

INSERT INTO task_applications(id,task_id,applicant_id,message,status,created_at,handled_at) VALUES
  (X'01a2d609f1f670f4b724a0687183b54e',X'01a2d609f1ba7420bad6913ed7236e93',X'01a2d609edcc71aeb9ad416de5ad5f67','我带上学期的复习提纲，周五之前都能约','ACCEPTED',@seed_time - INTERVAL 47 HOUR,@seed_time - INTERVAL 45 HOUR),
  (X'01a2d609f1f776bb9018db0b23ddc139',X'01a2d609f1ba7420bad6913ed7236e93',X'01a2d609eddc728083fdc9a8a55948b4','上学期刚学过，可以约周末上午。','REJECTED',@seed_time - INTERVAL 46 HOUR,@seed_time - INTERVAL 45 HOUR),
  (X'01a2d609f1f8700c8bece8831f8cdc96',X'01a2d609f1bb735fb23d2194ea450841',X'01a2d609edcb772e9ce66bd8403ac105','我有露营车，几点下楼啊','CANCELLED',@seed_time - INTERVAL 35 HOUR,@seed_time - INTERVAL 29 HOUR);

INSERT INTO task_applications(id,task_id,applicant_id,message,status,created_at) VALUES
  (X'01a2d609f1f9741a80a5126395fd99fc',X'01a2d609f1bf75c08e935b8dad03c3e3',X'01a2d609edee72fe9b4d9564a7f6437b','我有14寸的联想，明天能带去教室','PENDING',@seed_time - INTERVAL 4 MINUTE),
  (X'01a2d609f1fa761b962e186039bb101f',X'01a2d609f1bf75c08e935b8dad03c3e3',X'01a2d609eded710888559b5ce85556d8','你们能开远程吗？我的笔记本也是14寸','PENDING',@seed_time - INTERVAL 3 MINUTE),
  (X'01a2d609f1fb747593f77abfb4e4901e',X'01a2d609f1c075c1ab61371d6b079277',X'01a2d609edd47098aad9111a56a9dbcf','中文系，有校对经验','PENDING',@seed_time - INTERVAL 12 MINUTE),
  (X'01a2d609f1fc711db1fa7100c75a87e8',X'01a2d609f1c075c1ab61371d6b079277',X'01a2d609ede2775fb28c6330238e32be','今晚能看完','PENDING',@seed_time - INTERVAL 9 MINUTE),
  (X'01a2d609f1fe7504986f1e0bd293f41d',X'01a2d609f1c17133863e35b16e30b298',X'01a2d609edcc71aeb9ad416de5ad5f67','我平时管社团会议，有转接头，能提前来','PENDING',@seed_time - INTERVAL 8 MINUTE),
  (X'01a2d609f1ff701ead7bb278fba1d819',X'01a2d609f1c37609bb24dfc03edc2e8f',X'01a2d609edd27035bd0f9cedfe8713da','可以先发我听下','PENDING',@seed_time - INTERVAL 65 MINUTE),
  (X'01a2d609f200733e85be18a5c0a8a2a8',X'01a2d609f1c37609bb24dfc03edc2e8f',X'01a2d609edeb70b1b5e5a682e61e16bd','我有降噪的软件可以试试','PENDING',@seed_time - INTERVAL 46 MINUTE),
  (X'01a2d609f2017770b559879161a5657a',X'01a2d609f1c477538d6e30db109a07f6',X'01a2d609edcf755993a4f174eb820003','我有便携烙铁，明天中午在电子楼','PENDING',@seed_time - INTERVAL 12 MINUTE),
  (X'01a2d609f20275f995ee03806fa38819',X'01a2d609f1c572669d9e8d23d753c6e9',X'01a2d609eddd7055b5ecd0a6e057dffb','用研方向可以吗','PENDING',@seed_time - INTERVAL 145 MINUTE),
  (X'01a2d609f20374c88132d2feab3191c5',X'01a2d609f1c572669d9e8d23d753c6e9',X'01a2d609edcd72a3bdfa8bde4bbb63fa','投商分的，晚上有空','PENDING',@seed_time - INTERVAL 92 MINUTE),
  (X'01a2d609f2047470b599dac239622d90',X'01a2d609f1c770f38ec9bdc463787deb',X'01a2d609eded710888559b5ce85556d8','我会logic','PENDING',@seed_time - INTERVAL 21 MINUTE),
  (X'01a2d609f20571768cf8974ed00e4b90',X'01a2d609f1c9758ba08343f9823b1827',X'01a2d609edec74b9bb90068f7afd5af8','小米的行吗','PENDING',@seed_time - INTERVAL 301 MINUTE);

INSERT INTO task_applications(id,task_id,applicant_id,message,status,created_at) VALUES
  (X'01a2d609f20677daa5ed05404bb6fdda',X'01a2d609f1ca7506ac8db818c420acbf',X'01a2d609ede172f2b802a75a384c9b3d','我床上有一个','PENDING',@seed_time - INTERVAL 6 MINUTE),
  (X'01a2d609f20873618b06212fe7c5da95',X'01a2d609f1ca7506ac8db818c420acbf',X'01a2d609edd37214b8d062bfb14b5198','三脚架可以吗','PENDING',@seed_time - INTERVAL 3 MINUTE),
  (X'01a2d609f209755287d5f614eba5aca8',X'01a2d609f1cb77098b792b6a827254b4',X'01a2d609eddc728083fdc9a8a55948b4','我正好要去浦口排练 具体几点呀','PENDING',@seed_time - INTERVAL 13 MINUTE),
  (X'01a2d609f20a7400a2d49280b421ed4c',X'01a2d609f1cb77098b792b6a827254b4',X'01a2d609eded710888559b5ce85556d8','我就在隔壁排练','PENDING',@seed_time - INTERVAL 8 MINUTE),
  (X'01a2d609f20b75e698b395a0aa6b4f7f',X'01a2d609f1cd7284829200551a3a5601',X'01a2d609edec74b9bb90068f7afd5af8','可以，苏州校区的收吗','PENDING',@seed_time - INTERVAL 26 MINUTE);

INSERT INTO completion_proofs(id,delivery_deadline,task_id,submitter_id,description,submitted_at) VALUES
  (X'01a2d609f20c761cbb0c15d56435d115',(SELECT delivery_deadline FROM tasks WHERE id=X'01a2d609f13b74c9b565252a68f6dfb2'),X'01a2d609f13b74c9b565252a68f6dfb2',X'01a2d609edcc71aeb9ad416de5ad5f67','六张都在，逸夫楼连廊交的。清单拍给你了。',@seed_time - INTERVAL 149 HOUR),
  (X'01a2d609f20d75d699fb900c4958394a',(SELECT delivery_deadline FROM tasks WHERE id=X'01a2d609f13c7063a31e5d6b7240ae13'),X'01a2d609f13c7063a31e5d6b7240ae13',X'01a2d609edcd72a3bdfa8bde4bbb63fa','只拿到204的回执，206窗口说没查到。',@seed_time - INTERVAL 65 HOUR),
  (X'01a2d609f20e744ab46e192cda90e48b',(SELECT delivery_deadline FROM tasks WHERE id=X'01a2d609f1447376af14306dab6659d3'),X'01a2d609f1447376af14306dab6659d3',X'01a2d609edcc71aeb9ad416de5ad5f67','杜厦打印机旁边交给你了，三本都有绿便签。',@seed_time - INTERVAL 2 HOUR);
INSERT INTO completion_proof_files(proof_id,file_id,sort_order) VALUES(X'01a2d609f20c761cbb0c15d56435d115',X'01a2d609ee1a71afa86fbd50f8dd5667',0);
INSERT INTO task_disputes(id,task_id,initiator_id,initiator_role,reason,status,
                          ruling,ruling_note,handler_id,created_at,handled_at) VALUES
  (X'01a2d609f22772899fe7f28212218220',X'01a2d609f13c7063a31e5d6b7240ae13',X'01a2d609edcc71aeb9ad416de5ad5f67','REQUESTER','借用单有两间教室，回执上只有 204。想请值班员核对 206 是否录入；如果没有，我们得换一间做分组装配。','OPEN',NULL,NULL,NULL,@seed_time - INTERVAL 63 HOUR,NULL),
  (X'01a2d609f228708a98ee775f6ac947c5',X'01a2d609f13e7107957582b9881e0aa3',X'01a2d609edce714ba7ed95b0ef8a8f91','REQUESTER','彩排结束时侧门没有收到节目单。印店确认两包已经取走，场务只能临时用手机稿报幕。','RESOLVED','PROVIDER_BREACH','核对印店取件记录与侧门交接表后，确认未在约定时间送达，两包节目单由社团次日取回。',X'01a2d609edca720f87b0a7b59f575e94',@seed_time - INTERVAL 117 HOUR,@seed_time - INTERVAL 103 HOUR);
INSERT INTO task_disputes(id,task_id,initiator_id,initiator_role,reason,status,ruling,ruling_note,handler_id,created_at,handled_at) VALUES
  (X'01a2d609f2297205822de2274d9f8c68',X'01a2d609f1bc7575a792841cd4bb24a6',X'01a2d609edee72fe9b4d9564a7f6437b','PROVIDER','我到车棚才知道卖家已经把车卖了，没法试骑。发布人想先等卖家回消息，麻烦平台处理。','RESOLVED','NO_FAULT_RELEASE','双方确认车辆已售，没有试骑或交接，任务无法继续。取消任务并退还托管积分。',X'01a2d609edca720f87b0a7b59f575e94',@seed_time - INTERVAL 70 HOUR,@seed_time - INTERVAL 61 HOUR),
  (X'01a2d609f22a7681809c0e79e037a48e',X'01a2d609f1be7163b313aa30dde5b1d2',X'01a2d609eded710888559b5ce85556d8','PROVIDER','录完按主唱和和声交了两个文件。对方说只听到一轨，想请平台核对原来的分轨要求和提交说明。','OPEN',NULL,NULL,NULL,@seed_time - INTERVAL 5 HOUR,NULL);

INSERT INTO task_dispute_files(dispute_id,file_id,uploader_id,note,created_at)
VALUES(X'01a2d609f22772899fe7f28212218220',X'01a2d609ee1b707d8882673ff72f0fde',X'01a2d609edcc71aeb9ad416de5ad5f67','借用联写有 204 和 206，请与窗口回执核对。',@seed_time - INTERVAL 63 HOUR);

INSERT INTO task_histories(id,task_id,operator_id,event_type,to_status,created_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), id, requester_id, 'CREATED', IF(status IN ('PENDING_REVIEW','REJECTED'),'PENDING_REVIEW','OPEN'), created_at
FROM tasks;
INSERT INTO task_histories(id,task_id,operator_id,event_type,from_status,to_status,created_at) VALUES
  (X'01a2d609f2307060bb2f21f015bf5702',X'01a2d609f13f735ebac3d63ba3877256',X'01a2d609edcf755993a4f174eb820003','CANCELLED','OPEN','CANCELLED',@seed_time - INTERVAL 50 HOUR),
  (X'01a2d609f23172e990f507a81f197552',X'01a2d609f141777db191f3e856dc1a77',X'01a2d609edca720f87b0a7b59f575e94','REJECTED','PENDING_REVIEW','REJECTED',@seed_time - INTERVAL 95 HOUR),
  (X'01a2d609f23277b3bef91807c78c9971',X'01a2d609f13b74c9b565252a68f6dfb2',X'01a2d609edcc71aeb9ad416de5ad5f67','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 151 HOUR),
  (X'01a2d609f233773ca9d1abd3b1be55f4',X'01a2d609f13b74c9b565252a68f6dfb2',X'01a2d609edcc71aeb9ad416de5ad5f67','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 149 HOUR),
  (X'01a2d609f234708d9b5dea4c11b58603',X'01a2d609f13b74c9b565252a68f6dfb2',X'01a2d609edcb772e9ce66bd8403ac105','COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 148 HOUR),
  (X'01a2d609f2357735b32a4a2d978955ff',X'01a2d609f13c7063a31e5d6b7240ae13',X'01a2d609edcc71aeb9ad416de5ad5f67','APPLICATION_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 70 HOUR),
  (X'01a2d609f23674d198f8501bc633fdac',X'01a2d609f13c7063a31e5d6b7240ae13',X'01a2d609edcd72a3bdfa8bde4bbb63fa','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 65 HOUR),
  (X'01a2d609f23775df8d22b7060385fda6',X'01a2d609f13c7063a31e5d6b7240ae13',X'01a2d609edcc71aeb9ad416de5ad5f67','DISPUTE_OPENED','PENDING_CONFIRMATION','DISPUTED',@seed_time - INTERVAL 63 HOUR),
  (X'01a2d609f23976b090e8de6f9fea91b4',X'01a2d609f13e7107957582b9881e0aa3',X'01a2d609edce714ba7ed95b0ef8a8f91','APPLICATION_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 126 HOUR),
  (X'01a2d609f23a726887c184bd3a83b7f3',X'01a2d609f13e7107957582b9881e0aa3',X'01a2d609edce714ba7ed95b0ef8a8f91','DISPUTE_OPENED','IN_PROGRESS','DISPUTED',@seed_time - INTERVAL 117 HOUR),
  (X'01a2d609f23b77eca158264827a5e0c0',X'01a2d609f13e7107957582b9881e0aa3',X'01a2d609edca720f87b0a7b59f575e94','DISPUTE_RESOLVED','DISPUTED','CANCELLED',@seed_time - INTERVAL 103 HOUR),
  (X'01a2d609f23c73d0a250a0cc1e302a3d',X'01a2d609f1437777bec04b600c6e45d5',X'01a2d609eddc728083fdc9a8a55948b4','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 4 HOUR),
  (X'01a2d609f23d778b8717490b76deba8c',X'01a2d609f1447376af14306dab6659d3',X'01a2d609edcc71aeb9ad416de5ad5f67','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 7 HOUR),
  (X'01a2d609f23e75829cce28d2271c7761',X'01a2d609f1447376af14306dab6659d3',X'01a2d609edcc71aeb9ad416de5ad5f67','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 2 HOUR);
INSERT INTO reviews(id,task_id,reviewer_id,reviewee_id,reviewee_role,rating,comment,created_at)
VALUES (X'01a2d609f29974cc90843301e41a243d',X'01a2d609f13b74c9b565252a68f6dfb2',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edcc71aeb9ad416de5ad5f67','PROVIDER',5,'真借到了硬板！一张都没折，谢谢',@seed_time - INTERVAL 145 HOUR);

INSERT INTO completion_proofs(id,task_id,submitter_id,delivery_deadline,description,submitted_at,rejected_at,reject_reason) VALUES
  (X'01a2d609f20f72d2b206c569b81d94fd',X'01a2d609f1867658a85831c27d6e3063',X'01a2d609edce714ba7ed95b0ef8a8f91',@seed_time - INTERVAL 156 HOUR,'四张传好了，最后一张署名我裁掉了',@seed_time - INTERVAL 186 HOUR,NULL,NULL),
  (X'01a2d609f21076eca24986ef1a5cb630',X'01a2d609f1877139b0e359425522f4fb',X'01a2d609edcb772e9ce66bd8403ac105',@seed_time - INTERVAL 246 HOUR,'登录没事，上传完弹窗关不掉，图发了',@seed_time - INTERVAL 276 HOUR,NULL,NULL),
  (X'01a2d609f2117606b09452e2b9000fbb',X'01a2d609f188715ebd852c7d85bc7786',X'01a2d609eded710888559b5ce85556d8',@seed_time - INTERVAL 122 HOUR,'四五两首反了，最后一个返场没写在上面',@seed_time - INTERVAL 152 HOUR,NULL,NULL),
  (X'01a2d609f21377d2b2f3652cde91940f',X'01a2d609f18976a38bb61723f322ca9b',X'01a2d609edec74b9bb90068f7afd5af8',@seed_time - INTERVAL 176 HOUR,'孔径6，中心距32，单位毫米',@seed_time - INTERVAL 206 HOUR,NULL,NULL),
  (X'01a2d609f2147429b0356b58fc48bb2c',X'01a2d609f18a73d999c285537143d249',X'01a2d609edd37214b8d062bfb14b5198',@seed_time - INTERVAL 285 HOUR,'侧面视频发你了，最后十米有人挡了一下',@seed_time - INTERVAL 315 HOUR,NULL,NULL),
  (X'01a2d609f21570428b7c6fc489644fcf',X'01a2d609f18b76189bf2d4c21c356b61',X'01a2d609edcc71aeb9ad416de5ad5f67',@seed_time - INTERVAL 424 HOUR,'换我的线红灯亮了，原线拿掉没反应',@seed_time - INTERVAL 454 HOUR,NULL,NULL),
  (X'01a2d609f216727bafa2cba590fa3b46',X'01a2d609f18d75f0ab52b9a902fd3db4',X'01a2d609ede07077b1faed0636794008',@seed_time - INTERVAL 123 HOUR,'发了两段，中间手机跳了个提醒',@seed_time - INTERVAL 153 HOUR,NULL,NULL),
  (X'01a2d609f217709290e3a9aec9e1679f',X'01a2d609f18e7053a0529a3934b840a2',X'01a2d609edcb772e9ce66bd8403ac105',@seed_time - INTERVAL 214 HOUR,'两台都听得到，你的左耳声音小一点',@seed_time - INTERVAL 244 HOUR,NULL,NULL),
  (X'01a2d609f21873f4adbf44d80ce2fd05',X'01a2d609f18f7614a91b4c70582d9105',X'01a2d609edd775b38f1747b47a948533',@seed_time - INTERVAL 55 HOUR,'两个卡住了，另两个是静音轴没坏，弄好了',@seed_time - INTERVAL 85 HOUR,NULL,NULL),
  (X'01a2d609f21975c8854b1060fa7c9ff4',X'01a2d609f190713f891567d474210cbe',X'01a2d609edd47098aad9111a56a9dbcf',@seed_time - INTERVAL 38 HOUR,'新版十二本，旧版三本单放了',@seed_time - INTERVAL 68 HOUR,NULL,NULL),
  (X'01a2d609f21a719ea5f33d174f8b63db',X'01a2d609f19177798d6c007b6693134a',X'01a2d609edeb70b1b5e5a682e61e16bd',@seed_time - INTERVAL 217 HOUR,'18秒，54秒，还有1分58秒那句前面',@seed_time - INTERVAL 247 HOUR,NULL,NULL),
  (X'01a2d609f21c75638d25f5e3db7c70d8',X'01a2d609f19275419f8e4b699d169203',X'01a2d609edee72fe9b4d9564a7f6437b',@seed_time - INTERVAL 498 HOUR,'视频两个角度都发了，终点那条是竖的',@seed_time - INTERVAL 528 HOUR,NULL,NULL),
  (X'01a2d609f21d778eaf1f95eec8ac9fa4',X'01a2d609f19371dfa9132832149cd334',X'01a2d609edcc71aeb9ad416de5ad5f67',@seed_time - INTERVAL 96 HOUR,'同步软件反复自己启动，带你看了下启动项',@seed_time - INTERVAL 126 HOUR,NULL,NULL),
  (X'01a2d609f21e7083ac2c8a83e3d41ccb',X'01a2d609f194762ebd613c1bd6e1beb3',X'01a2d609edcd72a3bdfa8bde4bbb63fa',@seed_time - INTERVAL 169 HOUR,'按时间排好了，十二段，表格发你了',@seed_time - INTERVAL 199 HOUR,NULL,NULL),
  (X'01a2d609f21f722a87f84cceea8d5044',X'01a2d609f19670dfa68d6f81b3f02527',X'01a2d609edd673e8a202672e6bb973e3',@seed_time + INTERVAL 10 HOUR,'借完书还我了，线也在',@seed_time - INTERVAL 20 HOUR,NULL,NULL),
  (X'01a2d609f22077dfb2400a239f981a83',X'01a2d609f19977d09d1e0aa19e53e8fe',X'01a2d609eddc728083fdc9a8a55948b4',@seed_time + INTERVAL 7 HOUR,'最下面的按钮被输入框挡了一半，收键盘能点',@seed_time - INTERVAL 8 HOUR,@seed_time - INTERVAL 5 HOUR,'哪款手机呀？麻烦补一下型号和浏览器，我好复现。'),
  (X'01a2d609f221755193678d53372e3c93',X'01a2d609f19a72c480a1695d4854bf52',X'01a2d609eded710888559b5ce85556d8',@seed_time - INTERVAL 10 HOUR,'三支能用，两支要换电池。',@seed_time - INTERVAL 13 HOUR,@seed_time - INTERVAL 4 HOUR,'麻烦标上编号，方便下一场音响组来换电池。'),
  (X'01a2d609f2227392809ddb702557ea14',X'01a2d609f19a72c480a1695d4854bf52',X'01a2d609eded710888559b5ce85556d8',@seed_time + INTERVAL 20 HOUR,'一、三、四号正常。二号和五号电量不足，已贴纸条分开放。',@seed_time - INTERVAL 2 HOUR,NULL,NULL);
INSERT INTO completion_proofs(id,task_id,submitter_id,delivery_deadline,description,submitted_at,rejected_at,reject_reason) VALUES
  (X'01a2d609f22373b5833c173322c6c247',X'01a2d609f1ba7420bad6913ed7236e93',X'01a2d609edcc71aeb9ad416de5ad5f67',@seed_time - INTERVAL 22 HOUR,'两道都讲完了。第一题有环，第二题你自己排出来的 2、1、3 是对的。',@seed_time - INTERVAL 31 HOUR,NULL,NULL),
  (X'01a2d609f224771a843c49fcc3eddc1d',X'01a2d609f1bd746fb5413d91ff37926b',X'01a2d609edcb772e9ce66bd8403ac105',@seed_time + INTERVAL 5 HOUR,'接上了，后排看字也挺清楚。',@seed_time - INTERVAL 11 HOUR,@seed_time - INTERVAL 8 HOUR,'你试的是哪间呀？这层有两间，麻烦补下门牌号。'),
  (X'01a2d609f2267637b2061295a13e094d',X'01a2d609f1be7163b313aa30dde5b1d2',X'01a2d609eded710888559b5ce85556d8',@seed_time + INTERVAL 8 HOUR,'两条轨分别导出成 lead.wav 和 harmony.wav，开头都留了五秒空白录音，放在录音机卡里了。',@seed_time - INTERVAL 7 HOUR,NULL,NULL);

INSERT INTO task_negotiations(id,task_id,initiator_id,reason,status,created_at,expires_at,handler_id,handled_at,rejection_reason) VALUES
  (X'01a2d609f22b71b1a0aed24c8e1a7968',X'01a2d609f197717caa1c9d3786bafdc8',X'01a2d609edd37214b8d062bfb14b5198','车锁卡死了，等师傅过来估计就赶不上东门那家关门了，能换个人吗？','PENDING',@seed_time - INTERVAL 3 HOUR,@seed_time + INTERVAL 21 HOUR,NULL,NULL,NULL),
  (X'01a2d609f22c77888e1aee6c5215df4f',X'01a2d609f19871f08a21706c5a0b2607',X'01a2d609edce714ba7ed95b0ef8a8f91','教室换到楼下，那里有无线投屏，不用借线了。','ACCEPTED',@seed_time - INTERVAL 56 HOUR,@seed_time - INTERVAL 32 HOUR,X'01a2d609edcc71aeb9ad416de5ad5f67',@seed_time - INTERVAL 55 HOUR,NULL),
  (X'01a2d609f22d70c6b95b9fe9cb85765d',X'01a2d609f19f72de91f9c35c81e9b7af',X'01a2d609edcb772e9ce66bd8403ac105','厨房秤被借去做蛋糕了，我手里这个没电，怕赶不上了。','REJECTED',@seed_time - INTERVAL 10 HOUR,@seed_time + INTERVAL 14 HOUR,X'01a2d609edd673e8a202672e6bb973e3',@seed_time - INTERVAL 8 HOUR,'刚问了隔壁组，说马上还，下午还能试。'),
  (X'01a2d609f22e775299d16bec6ab7d60e',X'01a2d609f1a072328241408d1eb3906b',X'01a2d609edd775b38f1747b47a948533','工具盒里没有找到匹配的扳手。','WITHDRAWN',@seed_time - INTERVAL 16 HOUR,@seed_time + INTERVAL 8 HOUR,X'01a2d609edd775b38f1747b47a948533',@seed_time - INTERVAL 14 HOUR,NULL);
INSERT INTO task_histories(id,task_id,operator_id,event_type,from_status,to_status,created_at,note,negotiation_id,original_deadline,new_deadline) VALUES
  (X'01a2d609f23f72bcb738dd9e6c7d15f9',X'01a2d609f1867658a85831c27d6e3063',X'01a2d609edce714ba7ed95b0ef8a8f91','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 190 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f24072bab748d7e278a5b39d',X'01a2d609f1867658a85831c27d6e3063',X'01a2d609edce714ba7ed95b0ef8a8f91','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 186 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f24176f9838d90dfc4e790de',X'01a2d609f1867658a85831c27d6e3063',X'01a2d609edcb772e9ce66bd8403ac105','COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 184 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f2427337bf1de66e941d8038',X'01a2d609f1877139b0e359425522f4fb',X'01a2d609edcb772e9ce66bd8403ac105','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 280 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f2447534abef957fea9253fe',X'01a2d609f1877139b0e359425522f4fb',X'01a2d609edcb772e9ce66bd8403ac105','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 276 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f2457175855c63fbffa98822',X'01a2d609f1877139b0e359425522f4fb',X'01a2d609edcc71aeb9ad416de5ad5f67','COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 274 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f2467726b05b4fb8219ff483',X'01a2d609f188715ebd852c7d85bc7786',X'01a2d609eded710888559b5ce85556d8','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 156 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f2477738ac1ee9bce309bd9d',X'01a2d609f188715ebd852c7d85bc7786',X'01a2d609eded710888559b5ce85556d8','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 152 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f24870a1810aaab5a5b9bed6',X'01a2d609f188715ebd852c7d85bc7786',X'01a2d609edeb70b1b5e5a682e61e16bd','COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 150 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f2497234b6e0ec5dc957a8f9',X'01a2d609f18976a38bb61723f322ca9b',X'01a2d609edec74b9bb90068f7afd5af8','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 210 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f24a729b92b020ce73d2a468',X'01a2d609f18976a38bb61723f322ca9b',X'01a2d609edec74b9bb90068f7afd5af8','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 206 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f24b718093ae9a20d717c5c5',X'01a2d609f18976a38bb61723f322ca9b',X'01a2d609edee72fe9b4d9564a7f6437b','COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 204 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f24c729e806a3e3a63a5cc39',X'01a2d609f18a73d999c285537143d249',X'01a2d609edd37214b8d062bfb14b5198','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 319 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f24d70ad933a553eb883dc3d',X'01a2d609f18a73d999c285537143d249',X'01a2d609edd37214b8d062bfb14b5198','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 315 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f24f70579cee54a3a6578104',X'01a2d609f18a73d999c285537143d249',X'01a2d609edce714ba7ed95b0ef8a8f91','COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 313 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f250702ea791afea026606b6',X'01a2d609f18b76189bf2d4c21c356b61',X'01a2d609edcc71aeb9ad416de5ad5f67','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 458 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f251721ebda2f3dbb496a16d',X'01a2d609f18b76189bf2d4c21c356b61',X'01a2d609edcc71aeb9ad416de5ad5f67','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 454 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f25273b19a358e22961a8043',X'01a2d609f18b76189bf2d4c21c356b61',X'01a2d609edd37214b8d062bfb14b5198','COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 452 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f253724089be5c88d1804f8c',X'01a2d609f18d75f0ab52b9a902fd3db4',X'01a2d609ede07077b1faed0636794008','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 157 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f2547063842fbb2d91342daa',X'01a2d609f18d75f0ab52b9a902fd3db4',X'01a2d609ede07077b1faed0636794008','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 153 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f255734fbabf183857b30f82',X'01a2d609f18d75f0ab52b9a902fd3db4',X'01a2d609edcd72a3bdfa8bde4bbb63fa','COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 151 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f25677d5aaa0d34308d7c0ea',X'01a2d609f18e7053a0529a3934b840a2',X'01a2d609edcb772e9ce66bd8403ac105','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 248 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f25871b4a70daf320f0d08fe',X'01a2d609f18e7053a0529a3934b840a2',X'01a2d609edcb772e9ce66bd8403ac105','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 244 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f25970b5ae44f3e1b0e3a81a',X'01a2d609f18e7053a0529a3934b840a2',X'01a2d609edd47098aad9111a56a9dbcf','COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 242 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f25a70b693169d77ff9cd402',X'01a2d609f18f7614a91b4c70582d9105',X'01a2d609edd775b38f1747b47a948533','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 89 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f25b73b6acf0391dec2ddc64',X'01a2d609f18f7614a91b4c70582d9105',X'01a2d609edd775b38f1747b47a948533','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 85 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f25c7137860ef548d1c3b7f5',X'01a2d609f18f7614a91b4c70582d9105',X'01a2d609ede172f2b802a75a384c9b3d','COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 83 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f25d753e85b735adfc2f6c6b',X'01a2d609f190713f891567d474210cbe',X'01a2d609edd47098aad9111a56a9dbcf','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 72 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f25e753ab8b25ed6b2c2b45c',X'01a2d609f190713f891567d474210cbe',X'01a2d609edd47098aad9111a56a9dbcf','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 68 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f25f7247a99d2e9da774a227',X'01a2d609f190713f891567d474210cbe',X'01a2d609edd673e8a202672e6bb973e3','COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 66 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f260748faebd56419abcd07d',X'01a2d609f19177798d6c007b6693134a',X'01a2d609edeb70b1b5e5a682e61e16bd','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 251 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f26277f68a1374f1b7991d82',X'01a2d609f19177798d6c007b6693134a',X'01a2d609edeb70b1b5e5a682e61e16bd','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 247 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f263725fae255f2570669eb2',X'01a2d609f19177798d6c007b6693134a',X'01a2d609eded710888559b5ce85556d8','COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 245 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f26473aca49a220af070b7a6',X'01a2d609f19275419f8e4b699d169203',X'01a2d609edee72fe9b4d9564a7f6437b','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 532 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f2657104b7084d9b5cb7f6a6',X'01a2d609f19275419f8e4b699d169203',X'01a2d609edee72fe9b4d9564a7f6437b','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 528 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f26670b1a2ee35ce3a447965',X'01a2d609f19275419f8e4b699d169203',X'01a2d609edec74b9bb90068f7afd5af8','COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 526 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f26775f289049fcde07a8f84',X'01a2d609f19371dfa9132832149cd334',X'01a2d609edcc71aeb9ad416de5ad5f67','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 130 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f26874a193d6e546dbfc8b55',X'01a2d609f19371dfa9132832149cd334',X'01a2d609edcc71aeb9ad416de5ad5f67','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 126 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f2697462b52beaa2ef023f71',X'01a2d609f19371dfa9132832149cd334',X'01a2d609eddc728083fdc9a8a55948b4','COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 124 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f26a770bbcd8b18b48366e26',X'01a2d609f194762ebd613c1bd6e1beb3',X'01a2d609edcd72a3bdfa8bde4bbb63fa','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 203 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f26c705c9dbe17271118d7c9',X'01a2d609f194762ebd613c1bd6e1beb3',X'01a2d609edcd72a3bdfa8bde4bbb63fa','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 199 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f26d71cd8d919c1d4f7cc4ad',X'01a2d609f194762ebd613c1bd6e1beb3',X'01a2d609eddd7055b5ecd0a6e057dffb','COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 197 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f26e75ea90cdf7db937fc6ba',X'01a2d609f19670dfa68d6f81b3f02527',X'01a2d609edd673e8a202672e6bb973e3','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 24 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f26f76029e9f2187a506aa69',X'01a2d609f19670dfa68d6f81b3f02527',X'01a2d609edd673e8a202672e6bb973e3','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 20 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f270700c9ddeb8fac98abfbe',X'01a2d609f19670dfa68d6f81b3f02527',X'01a2d609edcb772e9ce66bd8403ac105','COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 18 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f271749a8bcd6e14066b2eb3',X'01a2d609f197717caa1c9d3786bafdc8',X'01a2d609edd37214b8d062bfb14b5198','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 16 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f2727363874f7ea4f3501c8f',X'01a2d609f19871f08a21706c5a0b2607',X'01a2d609edcc71aeb9ad416de5ad5f67','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 65 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f27375d7836321837748f479',X'01a2d609f19977d09d1e0aa19e53e8fe',X'01a2d609eddc728083fdc9a8a55948b4','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 27 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f27472d88287e18d46a1020f',X'01a2d609f19a72c480a1695d4854bf52',X'01a2d609eded710888559b5ce85556d8','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 44 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f27670c0a923203d58feaccb',X'01a2d609f19b77beab457b320393c0ea',X'01a2d609edec74b9bb90068f7afd5af8','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 32 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f27776fbba63fd64a1de7a77',X'01a2d609f19c715ba254b5a7e86dc44a',X'01a2d609edcd72a3bdfa8bde4bbb63fa','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 37 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f278722a8922e5f54387c18c',X'01a2d609f19f72de91f9c35c81e9b7af',X'01a2d609edcb772e9ce66bd8403ac105','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 21 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f27977c5ac79dfa1677c8eda',X'01a2d609f1a072328241408d1eb3906b',X'01a2d609edd775b38f1747b47a948533','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 43 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f27a70b9bc3c1183d976447d',X'01a2d609f197717caa1c9d3786bafdc8',X'01a2d609edd37214b8d062bfb14b5198','NEGOTIATION_REQUESTED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 3 HOUR,'车锁卡死了，等师傅过来估计就赶不上东门那家关门了，能换个人吗？',X'01a2d609f22b71b1a0aed24c8e1a7968',NULL,NULL),
  (X'01a2d609f27b75479268391134f898b7',X'01a2d609f19871f08a21706c5a0b2607',X'01a2d609edce714ba7ed95b0ef8a8f91','NEGOTIATION_REQUESTED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 56 HOUR,'教室换到楼下，那里有无线投屏，不用借线了。',X'01a2d609f22c77888e1aee6c5215df4f',NULL,NULL),
  (X'01a2d609f27c72ff96cc13ae4e6dbff5',X'01a2d609f19871f08a21706c5a0b2607',X'01a2d609edcc71aeb9ad416de5ad5f67','NEGOTIATION_ACCEPTED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 55 HOUR,NULL,X'01a2d609f22c77888e1aee6c5215df4f',NULL,NULL),
  (X'01a2d609f27d7785a2a75fe4a6118dba',X'01a2d609f19f72de91f9c35c81e9b7af',X'01a2d609edcb772e9ce66bd8403ac105','NEGOTIATION_REQUESTED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 10 HOUR,'厨房秤被借去做蛋糕了，我手里这个没电，怕赶不上了。',X'01a2d609f22d70c6b95b9fe9cb85765d',NULL,NULL),
  (X'01a2d609f27e763ba3992cc4661b8dc2',X'01a2d609f19f72de91f9c35c81e9b7af',X'01a2d609edd673e8a202672e6bb973e3','NEGOTIATION_REJECTED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 8 HOUR,'刚问了隔壁组，说马上还，下午还能试。',X'01a2d609f22d70c6b95b9fe9cb85765d',NULL,NULL),
  (X'01a2d609f27f77078efd48f8ee941c7e',X'01a2d609f1a072328241408d1eb3906b',X'01a2d609edd775b38f1747b47a948533','NEGOTIATION_REQUESTED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 16 HOUR,'工具盒里没有找到匹配的扳手。',X'01a2d609f22e775299d16bec6ab7d60e',NULL,NULL),
  (X'01a2d609f28076b5bd9adbc7b11a4fcd',X'01a2d609f1a072328241408d1eb3906b',X'01a2d609edd775b38f1747b47a948533','NEGOTIATION_WITHDRAWN','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 14 HOUR,NULL,X'01a2d609f22e775299d16bec6ab7d60e',NULL,NULL),
  (X'01a2d609f28271d78804fed8eae8a44b',X'01a2d609f19871f08a21706c5a0b2607',X'01a2d609edcc71aeb9ad416de5ad5f67','CANCELLED','IN_PROGRESS','CANCELLED',@seed_time - INTERVAL 55 HOUR,'双方协商解除',NULL,NULL,NULL),
  (X'01a2d609f28376678ab395d00b1b45db',X'01a2d609f19e772881b751023dbcb0a6',NULL,'CANCELLED','OPEN','CANCELLED',@seed_time - INTERVAL 59 HOUR,'招募到期',NULL,NULL,NULL),
  (X'01a2d609f2847628a4d41b5c66880ec7',X'01a2d609f19b77beab457b320393c0ea',X'01a2d609edee72fe9b4d9564a7f6437b','EXTENDED','IN_PROGRESS','IN_PROGRESS',@seed_time - INTERVAL 6 HOUR,'原型的结果页还没接好，改到明天再试。',NULL,@seed_time + INTERVAL 2 HOUR,@seed_time + INTERVAL 34 HOUR),
  (X'01a2d609f2857232863936cce78d9222',X'01a2d609f19977d09d1e0aa19e53e8fe',X'01a2d609eddc728083fdc9a8a55948b4','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 8 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f286726e929748905a8459f8',X'01a2d609f19977d09d1e0aa19e53e8fe',X'01a2d609edcc71aeb9ad416de5ad5f67','COMPLETION_REJECTED','PENDING_CONFIRMATION','IN_PROGRESS',@seed_time - INTERVAL 5 HOUR,'哪款手机呀？麻烦补一下型号和浏览器，我好复现。',NULL,@seed_time + INTERVAL 7 HOUR,@seed_time + INTERVAL 19 HOUR),
  (X'01a2d609f287700fb128608e52e2c206',X'01a2d609f19a72c480a1695d4854bf52',X'01a2d609eded710888559b5ce85556d8','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 13 HOUR,NULL,NULL,NULL,NULL),
  (X'01a2d609f28870ed9a097987a87fc5e7',X'01a2d609f19a72c480a1695d4854bf52',X'01a2d609edeb70b1b5e5a682e61e16bd','COMPLETION_REJECTED','PENDING_CONFIRMATION','IN_PROGRESS',@seed_time - INTERVAL 4 HOUR,'麻烦标上编号，方便下一场音响组来换电池。',NULL,@seed_time - INTERVAL 10 HOUR,@seed_time + INTERVAL 20 HOUR),
  (X'01a2d609f289740fae82ea8bf93c6657',X'01a2d609f19a72c480a1695d4854bf52',X'01a2d609eded710888559b5ce85556d8','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 2 HOUR,NULL,NULL,NULL,NULL);
INSERT INTO reviews(id,task_id,reviewer_id,reviewee_id,reviewee_role,rating,comment,created_at) VALUES
  (X'01a2d609f29a74849b69da2727e1d024',X'01a2d609f1867658a85831c27d6e3063',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edce714ba7ed95b0ef8a8f91','PROVIDER',5,'第三张比我拿扫描软件扫的清楚多了',@seed_time - INTERVAL 183 HOUR),
  (X'01a2d609f29b7007a7b7e368735c3ab1',X'01a2d609f1867658a85831c27d6e3063',X'01a2d609edce714ba7ed95b0ef8a8f91',X'01a2d609edcb772e9ce66bd8403ac105','REQUESTER',5,'提前夹好了页码，过去五分钟就拍完了',@seed_time - INTERVAL 182 HOUR),
  (X'01a2d609f29d735783f5e7dc3b584709',X'01a2d609f1877139b0e359425522f4fb',X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609edcb772e9ce66bd8403ac105','PROVIDER',5,'真有问题，幸好提前试了',@seed_time - INTERVAL 273 HOUR),
  (X'01a2d609f29e7251843446b9d1317616',X'01a2d609f1877139b0e359425522f4fb',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edcc71aeb9ad416de5ad5f67','REQUESTER',4,'找了两栋楼才找到你们，网站挺好看的',@seed_time - INTERVAL 272 HOUR),
  (X'01a2d609f29f74acaf66a869ccc76ae2',X'01a2d609f188715ebd852c7d85bc7786',X'01a2d609edeb70b1b5e5a682e61e16bd',X'01a2d609eded710888559b5ce85556d8','PROVIDER',4,'听得真快',@seed_time - INTERVAL 149 HOUR),
  (X'01a2d609f2a075efb25f0ee7eb19c499',X'01a2d609f188715ebd852c7d85bc7786',X'01a2d609eded710888559b5ce85556d8',X'01a2d609edeb70b1b5e5a682e61e16bd','REQUESTER',5,'连参考歌单都发了，很好找',@seed_time - INTERVAL 148 HOUR),
  (X'01a2d609f2a1724ab535fca61bdcf0eb',X'01a2d609f18976a38bb61723f322ca9b',X'01a2d609edee72fe9b4d9564a7f6437b',X'01a2d609edec74b9bb90068f7afd5af8','PROVIDER',5,'刚试装了，能用！',@seed_time - INTERVAL 203 HOUR),
  (X'01a2d609f2a27019aa7f0a7c778f21ca',X'01a2d609f18a73d999c285537143d249',X'01a2d609edce714ba7ed95b0ef8a8f91',X'01a2d609edd37214b8d062bfb14b5198','PROVIDER',5,'剪进去刚刚好 谢啦',@seed_time - INTERVAL 312 HOUR),
  (X'01a2d609f2a376bd951e1b081015b156',X'01a2d609f18a73d999c285537143d249',X'01a2d609edd37214b8d062bfb14b5198',X'01a2d609edce714ba7ed95b0ef8a8f91','REQUESTER',5,'提前告诉我穿什么颜色，一眼就找到了',@seed_time - INTERVAL 311 HOUR),
  (X'01a2d609f2a471438fc40ba464b29460',X'01a2d609f18b76189bf2d4c21c356b61',X'01a2d609edd37214b8d062bfb14b5198',X'01a2d609edcc71aeb9ad416de5ad5f67','PROVIDER',5,'省得重买了',@seed_time - INTERVAL 451 HOUR),
  (X'01a2d609f2a674b8bc958ba8cc523848',X'01a2d609f18b76189bf2d4c21c356b61',X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609edd37214b8d062bfb14b5198','REQUESTER',5,'人到得很快',@seed_time - INTERVAL 450 HOUR),
  (X'01a2d609f2a7742a920d649bde37f700',X'01a2d609f18d75f0ab52b9a902fd3db4',X'01a2d609edcd72a3bdfa8bde4bbb63fa',X'01a2d609ede07077b1faed0636794008','PROVIDER',3,'中间漏了几秒，后面能看清',@seed_time - INTERVAL 150 HOUR),
  (X'01a2d609f2a872a0ab9e41e464d1b0ca',X'01a2d609f18d75f0ab52b9a902fd3db4',X'01a2d609ede07077b1faed0636794008',X'01a2d609edcd72a3bdfa8bde4bbb63fa','REQUESTER',4,'等了会儿教室，其他都挺好',@seed_time - INTERVAL 149 HOUR),
  (X'01a2d609f2a97311948a7c748e706e07',X'01a2d609f18e7053a0529a3934b840a2',X'01a2d609edd47098aad9111a56a9dbcf',X'01a2d609edcb772e9ce66bd8403ac105','PROVIDER',5,'换副耳机就好了，谢了！',@seed_time - INTERVAL 241 HOUR),
  (X'01a2d609f2aa76d8ac2bb03a3c5878ab',X'01a2d609f18e7053a0529a3934b840a2',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edd47098aad9111a56a9dbcf','REQUESTER',5,'电池耳机全带了，直接就能试',@seed_time - INTERVAL 240 HOUR),
  (X'01a2d609f2ab7342820d61a423a1b3e1',X'01a2d609f18f7614a91b4c70582d9105',X'01a2d609ede172f2b802a75a384c9b3d',X'01a2d609edd775b38f1747b47a948533','PROVIDER',5,'还以为要赔一把键盘了',@seed_time - INTERVAL 82 HOUR),
  (X'01a2d609f2ac74aa8c17b961a2b93cf0',X'01a2d609f190713f891567d474210cbe',X'01a2d609edd673e8a202672e6bb973e3',X'01a2d609edd47098aad9111a56a9dbcf','PROVIDER',4,'回去又在箱底翻出一本新的',@seed_time - INTERVAL 65 HOUR),
  (X'01a2d609f2ae73988bc49b8c7fc100a6',X'01a2d609f190713f891567d474210cbe',X'01a2d609edd47098aad9111a56a9dbcf',X'01a2d609edd673e8a202672e6bb973e3','REQUESTER',5,'人好，还给了我一本想找的书',@seed_time - INTERVAL 64 HOUR),
  (X'01a2d609f2af703497372867d07b09b7',X'01a2d609f19177798d6c007b6693134a',X'01a2d609eded710888559b5ce85556d8',X'01a2d609edeb70b1b5e5a682e61e16bd','PROVIDER',5,'剪完刚好两分钟，谢谢',@seed_time - INTERVAL 244 HOUR),
  (X'01a2d609f2b0757ca98022449612c089',X'01a2d609f19177798d6c007b6693134a',X'01a2d609edeb70b1b5e5a682e61e16bd',X'01a2d609eded710888559b5ce85556d8','REQUESTER',5,'说清楚要留哪几句了',@seed_time - INTERVAL 243 HOUR),
  (X'01a2d609f2b1700283f4c6e3473029ba',X'01a2d609f19275419f8e4b699d169203',X'01a2d609edec74b9bb90068f7afd5af8',X'01a2d609edee72fe9b4d9564a7f6437b','PROVIDER',4,'最后那段很好笑，已经传群里了',@seed_time - INTERVAL 525 HOUR),
  (X'01a2d609f2b275d481827c3c2280d22b',X'01a2d609f19371dfa9132832149cd334',X'01a2d609eddc728083fdc9a8a55948b4',X'01a2d609edcc71aeb9ad416de5ad5f67','PROVIDER',5,'没催我加内存条，关了以后确实好多了',@seed_time - INTERVAL 123 HOUR),
  (X'01a2d609f2b374f59c1a02f9185be8f4',X'01a2d609f19371dfa9132832149cd334',X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609eddc728083fdc9a8a55948b4','REQUESTER',5,'报错时间都记下来了，省事',@seed_time - INTERVAL 122 HOUR),
  (X'01a2d609f2b47571b27ce0dc9249f880',X'01a2d609f194762ebd613c1bd6e1beb3',X'01a2d609eddd7055b5ecd0a6e057dffb',X'01a2d609edcd72a3bdfa8bde4bbb63fa','PROVIDER',2,'时间对的，中间跳了俩号没标',@seed_time - INTERVAL 196 HOUR);

INSERT INTO task_histories(id,task_id,operator_id,event_type,from_status,to_status,created_at,note,original_deadline,new_deadline) VALUES
  (X'01a2d609f28b76609dd5f86c0e727ee5',X'01a2d609f1ba7420bad6913ed7236e93',X'01a2d609edcb772e9ce66bd8403ac105','APPLICATION_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 45 HOUR,NULL,NULL,NULL),
  (X'01a2d609f28c7799a5dced1210b5a5f9',X'01a2d609f1ba7420bad6913ed7236e93',X'01a2d609edcc71aeb9ad416de5ad5f67','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 31 HOUR,NULL,NULL,NULL),
  (X'01a2d609f28d750abb77b1c573f35d38',X'01a2d609f1ba7420bad6913ed7236e93',X'01a2d609edcb772e9ce66bd8403ac105','COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED',@seed_time - INTERVAL 30 HOUR,NULL,NULL,NULL),
  (X'01a2d609f28e7027a1af1c3d3141e8ad',X'01a2d609f1bb735fb23d2194ea450841',X'01a2d609edd47098aad9111a56a9dbcf','CANCELLED','OPEN','CANCELLED',@seed_time - INTERVAL 29 HOUR,NULL,NULL,NULL),
  (X'01a2d609f28f7198a2eb410a167ef0c5',X'01a2d609f1bc7575a792841cd4bb24a6',X'01a2d609edee72fe9b4d9564a7f6437b','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 87 HOUR,NULL,NULL,NULL),
  (X'01a2d609f29070108cde12dd131efc5b',X'01a2d609f1bc7575a792841cd4bb24a6',X'01a2d609edee72fe9b4d9564a7f6437b','DISPUTE_OPENED','IN_PROGRESS','DISPUTED',@seed_time - INTERVAL 70 HOUR,'我到车棚才知道卖家已经把车卖了，没法试骑。发布人想先等卖家回消息，麻烦平台处理。',NULL,NULL),
  (X'01a2d609f29175fabebde69cd99498fd',X'01a2d609f1bc7575a792841cd4bb24a6',X'01a2d609edca720f87b0a7b59f575e94','DISPUTE_RESOLVED','DISPUTED','CANCELLED',@seed_time - INTERVAL 61 HOUR,'NO_FAULT_RELEASE',NULL,NULL),
  (X'01a2d609f292755d8569d2cfafac0e5a',X'01a2d609f1bd746fb5413d91ff37926b',X'01a2d609edcb772e9ce66bd8403ac105','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 19 HOUR,NULL,NULL,NULL),
  (X'01a2d609f29476d59f7308e0e62bbc8a',X'01a2d609f1bd746fb5413d91ff37926b',X'01a2d609edcb772e9ce66bd8403ac105','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 11 HOUR,NULL,NULL,NULL),
  (X'01a2d609f29575f9a9c8364c07a367c4',X'01a2d609f1bd746fb5413d91ff37926b',X'01a2d609edcc71aeb9ad416de5ad5f67','COMPLETION_REJECTED','PENDING_CONFIRMATION','IN_PROGRESS',@seed_time - INTERVAL 8 HOUR,'你试的是哪间呀？这层有两间，麻烦补下门牌号。',@seed_time + INTERVAL 5 HOUR,@seed_time + INTERVAL 16 HOUR),
  (X'01a2d609f296725282141346f99b4d87',X'01a2d609f1be7163b313aa30dde5b1d2',X'01a2d609eded710888559b5ce85556d8','DIRECT_ACCEPTED','OPEN','IN_PROGRESS',@seed_time - INTERVAL 22 HOUR,NULL,NULL,NULL),
  (X'01a2d609f29773a89aa534d2741cd62e',X'01a2d609f1be7163b313aa30dde5b1d2',X'01a2d609eded710888559b5ce85556d8','PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION',@seed_time - INTERVAL 7 HOUR,NULL,NULL,NULL),
  (X'01a2d609f2987442970ecb1baa0f4aa1',X'01a2d609f1be7163b313aa30dde5b1d2',X'01a2d609eded710888559b5ce85556d8','DISPUTE_OPENED','PENDING_CONFIRMATION','DISPUTED',@seed_time - INTERVAL 5 HOUR,'录完按主唱和和声交了两个文件。对方说只听到一轨，想请平台核对原来的分轨要求和提交说明。',NULL,NULL);

INSERT INTO reviews(id,task_id,reviewer_id,reviewee_id,reviewee_role,rating,comment,created_at) VALUES
  (X'01a2d609f2b57276a15e4348e8d9c812',X'01a2d609f1ba7420bad6913ed7236e93',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edcc71aeb9ad416de5ad5f67','PROVIDER',5,'终于懂了！我之前一直把读读也连条边，怪不得每题都有环……',@seed_time - INTERVAL 29 HOUR),
  (X'01a2d609f2b6738caa9bc5d146ad06d6',X'01a2d609f1ba7420bad6913ed7236e93',X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609edcb772e9ce66bd8403ac105','REQUESTER',4,'第一题图都画好了，省了不少时间。下回换个好找点的讨论室吧',@seed_time - INTERVAL 26 HOUR);

UPDATE tasks SET terms_version=2, updated_at=updated_at WHERE id IN (X'01a2d609f19977d09d1e0aa19e53e8fe',X'01a2d609f19a72c480a1695d4854bf52',X'01a2d609f19b77beab457b320393c0ea',X'01a2d609f1bd746fb5413d91ff37926b');

INSERT INTO content_review_tickets(id,target_type,target_id,author_id,text_snapshot,file_ids,hit_reason,status,
                                   handler_id,decision_note,created_at,handled_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), 'TASK',id,requester_id,
       JSON_MERGE_PATCH(JSON_OBJECT(),JSON_OBJECT(
           'title',title,'description',description,'campus',campus,'location',location,
           'deliveryLocation',delivery_location,'rewardDescription',reward_description,
           'completionStandard',completion_standard,'routeHint',route_hint,'termsVersion',CAST(terms_version AS CHAR))),
       JSON_ARRAY(),'签到',IF(status='REJECTED','REJECTED','PENDING'),IF(status='REJECTED',X'01a2d609edca720f87b0a7b59f575e94',NULL),
       rejection_reason,created_at,IF(status='REJECTED',updated_at,NULL)
FROM tasks WHERE status IN ('PENDING_REVIEW','REJECTED');

INSERT INTO content_review_tickets(id,target_type,target_id,author_id,text_snapshot,file_ids,hit_reason,status,
                                   handler_id,decision_note,created_at,handled_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), 'POST',p.id,p.author_id,JSON_OBJECT('title',p.title,'content',p.content,'tags',
       COALESCE((SELECT JSON_ARRAYAGG(tag) OVER (ORDER BY slot ROWS BETWEEN UNBOUNDED PRECEDING AND UNBOUNDED FOLLOWING)
                 FROM post_tags WHERE post_id=p.id LIMIT 1),JSON_ARRAY())),
       JSON_ARRAY(),'签到',CASE p.id WHEN X'01a2d609ef6f718dad3eeeff5dcdd956' THEN 'APPROVED' WHEN X'01a2d609ef7075d1bc849aab8d463352' THEN 'REJECTED' ELSE 'PENDING' END,
       IF(p.status='PENDING_REVIEW',NULL,X'01a2d609edca720f87b0a7b59f575e94'),
       CASE p.id WHEN X'01a2d609ef6f718dad3eeeff5dcdd956' THEN '志愿者本人到场登记，允许发布。' WHEN X'01a2d609ef7075d1bc849aab8d463352' THEN '讲座须本人到场签到，请勿找人代签。' END,
       p.created_at,IF(p.status='PENDING_REVIEW',NULL,p.created_at+INTERVAL 30 MINUTE)
FROM posts p WHERE p.status='PENDING_REVIEW' OR p.id IN (X'01a2d609ef6f718dad3eeeff5dcdd956',X'01a2d609ef7075d1bc849aab8d463352');

INSERT INTO conversations(id,user_a_id,user_b_id,created_at) VALUES
  (X'01a2d609f2ba752280ba5490a3dba20b',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edcc71aeb9ad416de5ad5f67',@seed_time - INTERVAL 151 HOUR),(X'01a2d609f2bb7630baa9164f9d2e1839',X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609edcd72a3bdfa8bde4bbb63fa',@seed_time - INTERVAL 70 HOUR),
  (X'01a2d609f2bc755a94cefd02a9c9f65f',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609ede07077b1faed0636794008',@seed_time - INTERVAL 8 HOUR),(X'01a2d609f2bd71dd95b7223e5a556da3',X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609eddc728083fdc9a8a55948b4',@seed_time - INTERVAL 4 HOUR);
INSERT INTO messages(id,message_sequence,conversation_id,sender_id,preview,content,created_at) VALUES
  (X'01a2d609f2e57194b591fea36012a219',1,X'01a2d609f2ba752280ba5490a3dba20b',X'01a2d609edcb772e9ce66bd8403ac105','拿写着展签二校那个袋子，01到06都在吗',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f13b74c9b565252a68f6dfb2')),JSON_OBJECT('type','text','text','拿写着展签二校那个袋子，01到06都在吗')),@seed_time - INTERVAL 151 HOUR),
  (X'01a2d609f2e677de8477925fba68b692',2,X'01a2d609f2ba752280ba5490a3dba20b',X'01a2d609edcc71aeb9ad416de5ad5f67','展签交接的签收存根[图片]',JSON_ARRAY(JSON_OBJECT('type','text','text','展签交接的签收存根'),JSON_OBJECT('type','image','fileId',BIN_TO_UUID(X'01a2d609ee1c708cb9fd2410b349434b'))),@seed_time - INTERVAL 149 HOUR),
  (X'01a2d609f2e87566bb7cb25ab5aade55',3,X'01a2d609f2ba752280ba5490a3dba20b',X'01a2d609edcb772e9ce66bd8403ac105','收到！你垫的板子我去还吧',JSON_ARRAY(JSON_OBJECT('type','text','text','收到！你垫的板子我去还吧')),@seed_time - INTERVAL 148 HOUR),
  (X'01a2d609f2e973c39a3a4e45f6accee2',1,X'01a2d609f2bb7630baa9164f9d2e1839',X'01a2d609edcc71aeb9ad416de5ad5f67','204装配，206复查。能开在一张上也行，两个房号都要有',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f13c7063a31e5d6b7240ae13')),JSON_OBJECT('type','text','text','204装配，206复查。能开在一张上也行，两个房号都要有')),@seed_time - INTERVAL 69 HOUR),
  (X'01a2d609f2ea77b7a9133e57f3b79f2d',2,X'01a2d609f2bb7630baa9164f9d2e1839',X'01a2d609edcd72a3bdfa8bde4bbb63fa','只开了204的，刚换班说是查不到206。我先把这张交上去了',JSON_ARRAY(JSON_OBJECT('type','text','text','只开了204的，刚换班说是查不到206。我先把这张交上去了')),@seed_time - INTERVAL 65 HOUR),
  (X'01a2d609f2eb71c0a9ab425a016e069b',3,X'01a2d609f2bb7630baa9164f9d2e1839',X'01a2d609edcc71aeb9ad416de5ad5f67','那明天第二组去哪装啊……我把申请联也传了，等平台看下吧',JSON_ARRAY(JSON_OBJECT('type','text','text','那明天第二组去哪装啊……我把申请联也传了，等平台看下吧')),@seed_time - INTERVAL 63 HOUR),
  (X'01a2d609f2ec711bbb66fee26017e138',1,X'01a2d609f2bc755a94cefd02a9c9f65f',X'01a2d609ede07077b1faed0636794008','原稿是pdf还是全是截图啊',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f142728ea2480c8036347fe7')),JSON_OBJECT('type','text','text','原稿是pdf还是全是截图啊')),@seed_time - INTERVAL 7 HOUR),
  (X'01a2d609f2ed73ca85417672da00a889',2,X'01a2d609f2bc755a94cefd02a9c9f65f',X'01a2d609edcb772e9ce66bd8403ac105','平板导的pdf，我为了拼起来截了图……',JSON_ARRAY(JSON_OBJECT('type','text','text','平板导的pdf，我为了拼起来截了图……')),@seed_time - INTERVAL 5 HOUR),
  (X'01a2d609f2ee70cfa6ebe032199d3ff7',3,X'01a2d609f2bc755a94cefd02a9c9f65f',X'01a2d609ede07077b1faed0636794008','别截图，原文件带来，打印的时候一张排多页就行',JSON_ARRAY(JSON_OBJECT('type','text','text','别截图，原文件带来，打印的时候一张排多页就行')),@seed_time - INTERVAL 3 HOUR),
  (X'01a2d609f2ef722f966e3f5c7ed334a4',1,X'01a2d609f2bd71dd95b7223e5a556da3',X'01a2d609eddc728083fdc9a8a55948b4','合盖的时候接电源了吗',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f1437777bec04b600c6e45d5')),JSON_OBJECT('type','text','text','合盖的时候接电源了吗')),@seed_time - INTERVAL 3 HOUR),
  (X'01a2d609f2f077a89b24b5911fa3f3b5',2,X'01a2d609f2bd71dd95b7223e5a556da3',X'01a2d609edcc71aeb9ad416de5ad5f67','接了，转接头也换过了，咱俩到时候拿同一根线试吧',JSON_ARRAY(JSON_OBJECT('type','text','text','接了，转接头也换过了，咱俩到时候拿同一根线试吧')),@seed_time - INTERVAL 2 HOUR);

INSERT INTO conversations(id,user_a_id,user_b_id,created_at) VALUES
  (X'01a2d609f2be71e0b2e57ff7bef86b8e',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edd37214b8d062bfb14b5198',@seed_time - INTERVAL 187 MINUTE),
  (X'01a2d609f2bf743784ac4b010cb49ccf',X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609edd775b38f1747b47a948533',@seed_time - INTERVAL 2130 MINUTE),
  (X'01a2d609f2c073c68949c1f837a038cf',X'01a2d609edeb70b1b5e5a682e61e16bd',X'01a2d609eded710888559b5ce85556d8',@seed_time - INTERVAL 248 MINUTE),
  (X'01a2d609f2c1752b91460029148b46bb',X'01a2d609edec74b9bb90068f7afd5af8',X'01a2d609edee72fe9b4d9564a7f6437b',@seed_time - INTERVAL 372 MINUTE),
  (X'01a2d609f2c37026b4ae80a6c142df33',X'01a2d609edd37214b8d062bfb14b5198',X'01a2d609edd775b38f1747b47a948533',@seed_time - INTERVAL 319 MINUTE),
  (X'01a2d609f2c475139ceb02a436dc7688',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edce714ba7ed95b0ef8a8f91',@seed_time - INTERVAL 9 MINUTE),
  (X'01a2d609f2c5732eaa82f5681479dad5',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edd47098aad9111a56a9dbcf',@seed_time - INTERVAL 413 MINUTE),
  (X'01a2d609f2c670bf85e42c3dd4675e93',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edd673e8a202672e6bb973e3',@seed_time - INTERVAL 512 MINUTE),
  (X'01a2d609f2c774bb9f2efad67ce5cacf',X'01a2d609edcf755993a4f174eb820003',X'01a2d609edd9772b90eadd8dfd74d9fb',@seed_time - INTERVAL 380 MINUTE),
  (X'01a2d609f2c871aa86614088f694293d',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609ede4737e980baaafac09c916',@seed_time - INTERVAL 47 MINUTE),
  (X'01a2d609f2c973f38f87c862a5ca99cb',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edfa73ecb882137118107238',@seed_time - INTERVAL 1607 MINUTE);
INSERT INTO messages(id,message_sequence,conversation_id,sender_id,preview,content,created_at) VALUES
  (X'01a2d609f2f27249afe375b9e82e9d61',1,X'01a2d609f2be71e0b2e57ff7bef86b8e',X'01a2d609edd37214b8d062bfb14b5198','换锁的还没来，露营车晚点还能退不',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f197717caa1c9d3786bafdc8')),JSON_OBJECT('type','text','text','换锁的还没来，露营车晚点还能退不')),@seed_time - INTERVAL 187 MINUTE),
  (X'01a2d609f2f374f3a2fb98fe5cdd111f',2,X'01a2d609f2be71e0b2e57ff7bef86b8e',X'01a2d609edcb772e9ce66bd8403ac105','我问问东门店里，你那边还要多久',JSON_ARRAY(JSON_OBJECT('type','text','text','我问问东门店里，你那边还要多久')),@seed_time - INTERVAL 182 MINUTE),
  (X'01a2d609f2f47474a75dcf9c7332dae6',3,X'01a2d609f2be71e0b2e57ff7bef86b8e',X'01a2d609edd37214b8d062bfb14b5198','他刚说还要一个多钟头。我点了取消，你先找别人吧',JSON_ARRAY(JSON_OBJECT('type','text','text','他刚说还要一个多钟头。我点了取消，你先找别人吧')),@seed_time - INTERVAL 175 MINUTE),
  (X'01a2d609f2f57431869642302505a7b6',1,X'01a2d609f2bf743784ac4b010cb49ccf',X'01a2d609edcc71aeb9ad416de5ad5f67','那根线留着没，我拿回去测下',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef2472db87e4d55fed5c95e7')),JSON_OBJECT('type','text','text','那根线留着没，我拿回去测下')),@seed_time - INTERVAL 2130 MINUTE),
  (X'01a2d609f2f676c18805cd15719cf24a',2,X'01a2d609f2bf743784ac4b010cb49ccf',X'01a2d609edd775b38f1747b47a948533','留着，缠红胶带的那根',JSON_ARRAY(JSON_OBJECT('type','text','text','留着，缠红胶带的那根')),@seed_time - INTERVAL 2125 MINUTE),
  (X'01a2d609f2f7774e9fc73a95a699769d',3,X'01a2d609f2bf743784ac4b010cb49ccf',X'01a2d609edcc71aeb9ad416de5ad5f67','成，我拿条新的跟你换',JSON_ARRAY(JSON_OBJECT('type','text','text','成，我拿条新的跟你换')),@seed_time - INTERVAL 2118 MINUTE),
  (X'01a2d609f2f87278be0aa585ecefd825',4,X'01a2d609f2bf743784ac4b010cb49ccf',X'01a2d609edd775b38f1747b47a948533','放工具箱最上面了',JSON_ARRAY(JSON_OBJECT('type','text','text','放工具箱最上面了')),@seed_time - INTERVAL 2109 MINUTE),
  (X'01a2d609f2f97206becd4a5970491e80',1,X'01a2d609f2c073c68949c1f837a038cf',X'01a2d609edeb70b1b5e5a682e61e16bd','没电的是几号来着',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f19a72c480a1695d4854bf52')),JSON_OBJECT('type','text','text','没电的是几号来着')),@seed_time - INTERVAL 248 MINUTE),
  (X'01a2d609f2fa748e89b267c3c34c7b5c',2,X'01a2d609f2c073c68949c1f837a038cf',X'01a2d609eded710888559b5ce85556d8','好像是2和5，我再去看眼',JSON_ARRAY(JSON_OBJECT('type','text','text','好像是2和5，我再去看眼')),@seed_time - INTERVAL 243 MINUTE),
  (X'01a2d609f2fc7334b242b40ebd8ae7c2',3,X'01a2d609f2c073c68949c1f837a038cf',X'01a2d609edeb70b1b5e5a682e61e16bd','帮我在任务里补一下，明天方便换',JSON_ARRAY(JSON_OBJECT('type','text','text','帮我在任务里补一下，明天方便换')),@seed_time - INTERVAL 236 MINUTE),
  (X'01a2d609f2fd7039b7487abeeb4c57fc',4,X'01a2d609f2c073c68949c1f837a038cf',X'01a2d609eded710888559b5ce85556d8','好了 旧电池也卸下来了',JSON_ARRAY(JSON_OBJECT('type','text','text','好了 旧电池也卸下来了')),@seed_time - INTERVAL 227 MINUTE),
  (X'01a2d609f2fe72b1ac2e8da5bb3dd25a',1,X'01a2d609f2c1752b91460029148b46bb',X'01a2d609edec74b9bb90068f7afd5af8','现在点下一步一直转圈，是还没接好吗',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f19b77beab457b320393c0ea')),JSON_OBJECT('type','text','text','现在点下一步一直转圈，是还没接好吗')),@seed_time - INTERVAL 372 MINUTE),
  (X'01a2d609f2ff7498a4319bc327508f04',2,X'01a2d609f2c1752b91460029148b46bb',X'01a2d609edee72fe9b4d9564a7f6437b','对，结果那页还在改。我把时间延了，明天再麻烦你试一下',JSON_ARRAY(JSON_OBJECT('type','text','text','对，结果那页还在改。我把时间延了，明天再麻烦你试一下')),@seed_time - INTERVAL 367 MINUTE),
  (X'01a2d609f30072d6a55e764936552c7a',3,X'01a2d609f2c1752b91460029148b46bb',X'01a2d609edec74b9bb90068f7afd5af8','ok 那我跑完步来',JSON_ARRAY(JSON_OBJECT('type','text','text','ok 那我跑完步来')),@seed_time - INTERVAL 360 MINUTE),
  (X'01a2d609f30172d2a7785f71d32a9fc8',1,X'01a2d609f2c37026b4ae80a6c142df33',X'01a2d609edd37214b8d062bfb14b5198','我前胎比较宽，那个挡泥板多宽的',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef1670229d68754db1a99a6f')),JSON_OBJECT('type','text','text','我前胎比较宽，那个挡泥板多宽的')),@seed_time - INTERVAL 319 MINUTE),
  (X'01a2d609f302735ab10792c128bd6fa7',2,X'01a2d609f2c37026b4ae80a6c142df33',X'01a2d609edd775b38f1747b47a948533','等下 我量一下',JSON_ARRAY(JSON_OBJECT('type','text','text','等下 我量一下')),@seed_time - INTERVAL 314 MINUTE),
  (X'01a2d609f303742eb1dcc89736df4fde',3,X'01a2d609f2c37026b4ae80a6c142df33',X'01a2d609edd775b38f1747b47a948533','最宽七厘米多 你骑过来试试？',JSON_ARRAY(JSON_OBJECT('type','text','text','最宽七厘米多 你骑过来试试？')),@seed_time - INTERVAL 307 MINUTE),
  (X'01a2d609f304764db33370a2430b0485',4,X'01a2d609f2c37026b4ae80a6c142df33',X'01a2d609edd37214b8d062bfb14b5198','好 那我吃完去东门',JSON_ARRAY(JSON_OBJECT('type','text','text','好 那我吃完去东门')),@seed_time - INTERVAL 298 MINUTE),
  (X'01a2d609f30673598914cfd098c45c58',1,X'01a2d609f2c475139ceb02a436dc7688',X'01a2d609edce714ba7ed95b0ef8a8f91','你那个孔再往外挪一点，别打到耳朵了',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef107677bbe0ec7184b927dc')),JSON_OBJECT('type','text','text','你那个孔再往外挪一点，别打到耳朵了')),@seed_time - INTERVAL 9 MINUTE),
  (X'01a2d609f3077193b611a5520c2f4de5',2,X'01a2d609f2c475139ceb02a436dc7688',X'01a2d609edcb772e9ce66bd8403ac105','好险 差点发去印了',JSON_ARRAY(JSON_OBJECT('type','text','text','好险 差点发去印了')),@seed_time - INTERVAL 6 MINUTE),
  (X'01a2d609f3087568b027a3621907556c',3,X'01a2d609f2c475139ceb02a436dc7688',X'01a2d609edce714ba7ed95b0ef8a8f91','我还有俩透明卡套你也拿去吧',JSON_ARRAY(JSON_OBJECT('type','text','text','我还有俩透明卡套你也拿去吧')),@seed_time - INTERVAL 4 MINUTE),
  (X'01a2d609f30970b1b9484b6730640106',1,X'01a2d609f2c5732eaa82f5681479dad5',X'01a2d609edd47098aad9111a56a9dbcf','看了下，长日将尽是平装的，还要吗',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef377630aa30b659eafb5fda')),JSON_OBJECT('type','text','text','看了下，长日将尽是平装的，还要吗')),@seed_time - INTERVAL 413 MINUTE),
  (X'01a2d609f30a706e8933a778f59d5c3a',2,X'01a2d609f2c5732eaa82f5681479dad5',X'01a2d609edcb772e9ce66bd8403ac105','那我拿夜晚的潜水艇吧',JSON_ARRAY(JSON_OBJECT('type','text','text','那我拿夜晚的潜水艇吧')),@seed_time - INTERVAL 408 MINUTE),
  (X'01a2d609f30b70fab22f013ad65e1127',3,X'01a2d609f2c5732eaa82f5681479dad5',X'01a2d609edd47098aad9111a56a9dbcf','成，我跟箱子一块带去',JSON_ARRAY(JSON_OBJECT('type','text','text','成，我跟箱子一块带去')),@seed_time - INTERVAL 401 MINUTE),
  (X'01a2d609f30c77de99d7aa2f2f7839e6',1,X'01a2d609f2c670bf85e42c3dd4675e93',X'01a2d609edd673e8a202672e6bb973e3','隔壁做蛋糕的那组说十分钟就把秤拿回来',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f19f72de91f9c35c81e9b7af')),JSON_OBJECT('type','text','text','隔壁做蛋糕的那组说十分钟就把秤拿回来')),@seed_time - INTERVAL 512 MINUTE),
  (X'01a2d609f30d702daa9869152fc1dc13',2,X'01a2d609f2c670bf85e42c3dd4675e93',X'01a2d609edcb772e9ce66bd8403ac105','好，那我下午去试包几个',JSON_ARRAY(JSON_OBJECT('type','text','text','好，那我下午去试包几个')),@seed_time - INTERVAL 507 MINUTE),
  (X'01a2d609f30f72f482af20bb14c0b53d',3,X'01a2d609f2c670bf85e42c3dd4675e93',X'01a2d609edd673e8a202672e6bb973e3','你先把空碗放上去归零哈',JSON_ARRAY(JSON_OBJECT('type','text','text','你先把空碗放上去归零哈')),@seed_time - INTERVAL 500 MINUTE),
  (X'01a2d609f310723bb781f8eaa59a0c6d',1,X'01a2d609f2c774bb9f2efad67ce5cacf',X'01a2d609edcf755993a4f174eb820003','下周日九点？我带筐球来',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef1e730d93e5836b4a13231a')),JSON_OBJECT('type','text','text','下周日九点？我带筐球来')),@seed_time - INTERVAL 380 MINUTE),
  (X'01a2d609f31171758f220002b547d174',2,X'01a2d609f2c774bb9f2efad67ce5cacf',X'01a2d609edd9772b90eadd8dfd74d9fb','对，西门见，我去借拍子',JSON_ARRAY(JSON_OBJECT('type','text','text','对，西门见，我去借拍子')),@seed_time - INTERVAL 375 MINUTE),
  (X'01a2d609f31274b9a9bebee7f07cf611',1,X'01a2d609f2c871aa86614088f694293d',X'01a2d609ede4737e980baaafac09c916','想再试印几张明信片，能匀五张卡纸吗',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef1376dda5f366c911781bf7')),JSON_OBJECT('type','text','text','想再试印几张明信片，能匀五张卡纸吗')),@seed_time - INTERVAL 47 MINUTE),
  (X'01a2d609f31377a196811e06e46b9f87',2,X'01a2d609f2c871aa86614088f694293d',X'01a2d609edcb772e9ce66bd8403ac105','有白的和米黄的',JSON_ARRAY(JSON_OBJECT('type','text','text','有白的和米黄的')),@seed_time - INTERVAL 42 MINUTE),
  (X'01a2d609f3147107810fbfdb8a422bd5',3,X'01a2d609f2c871aa86614088f694293d',X'01a2d609ede4737e980baaafac09c916','白的吧，我把上回借的夹子顺便带去',JSON_ARRAY(JSON_OBJECT('type','text','text','白的吧，我把上回借的夹子顺便带去')),@seed_time - INTERVAL 35 MINUTE),
  (X'01a2d609f3157347abfd10e994b6282d',1,X'01a2d609f2c973f38f87c862a5ca99cb',X'01a2d609edfa73ecb882137118107238','手账有需要团购吗',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef317519825df1280194baa8')),JSON_OBJECT('type','text','text','手账有需要团购吗')),@seed_time - INTERVAL 1607 MINUTE),
  (X'01a2d609f31670478acb3c9133bcccc5',2,X'01a2d609f2c973f38f87c862a5ca99cb',X'01a2d609edcb772e9ce66bd8403ac105','不用了 就买一本',JSON_ARRAY(JSON_OBJECT('type','text','text','不用了 就买一本')),@seed_time - INTERVAL 1602 MINUTE),
  (X'01a2d609f31776208c050731eb2d16bd',3,X'01a2d609f2c973f38f87c862a5ca99cb',X'01a2d609edfa73ecb882137118107238','我们整箱订有折扣，进群每天都有报价',JSON_ARRAY(JSON_OBJECT('type','text','text','我们整箱订有折扣，进群每天都有报价')),@seed_time - INTERVAL 1595 MINUTE),
  (X'01a2d609f31875bca96391715fff030c',4,X'01a2d609f2c973f38f87c862a5ca99cb',X'01a2d609edcb772e9ce66bd8403ac105','不需要 别再发了',JSON_ARRAY(JSON_OBJECT('type','text','text','不需要 别再发了')),@seed_time - INTERVAL 1586 MINUTE),
  (X'01a2d609f31a72838611a741e792360a',5,X'01a2d609f2c973f38f87c862a5ca99cb',X'01a2d609edfa73ecb882137118107238','这周的团购单先看看呗',JSON_ARRAY(JSON_OBJECT('type','text','text','这周的团购单先看看呗')),@seed_time - INTERVAL 1575 MINUTE);

INSERT INTO conversations(id,user_a_id,user_b_id,created_at) VALUES
  (X'01a2d609f2ca7323b2a0e726b7f61071',X'01a2d609edcd72a3bdfa8bde4bbb63fa',X'01a2d609edf17634a70e0189c7d72b6c',@seed_time - INTERVAL 50 MINUTE),
  (X'01a2d609f2cb72b9a332e2c7b4ae402a',X'01a2d609edcd72a3bdfa8bde4bbb63fa',X'01a2d609edd07742bfba8857867d0ebc',@seed_time - INTERVAL 39 MINUTE),
  (X'01a2d609f2cd72a8820c32a026565eb4',X'01a2d609edcf755993a4f174eb820003',X'01a2d609edd37214b8d062bfb14b5198',@seed_time - INTERVAL 135 MINUTE),
  (X'01a2d609f2ce71a7b7d0685456e6867e',X'01a2d609edeb70b1b5e5a682e61e16bd',X'01a2d609edf376199ccccd14d4d10cb6',@seed_time - INTERVAL 432 MINUTE),
  (X'01a2d609f2cf77378d666d7868bed49f',X'01a2d609edec74b9bb90068f7afd5af8',X'01a2d609edf275dfb36a93820924b262',@seed_time - INTERVAL 109 MINUTE),
  (X'01a2d609f2d070b0a6a410042fb1daf6',X'01a2d609edec74b9bb90068f7afd5af8',X'01a2d609edf771faa10fda5c8cf474ff',@seed_time - INTERVAL 81 MINUTE),
  (X'01a2d609f2d1726d9f21c2c24f96f471',X'01a2d609edd37214b8d062bfb14b5198',X'01a2d609edd673e8a202672e6bb973e3',@seed_time - INTERVAL 8191 MINUTE),
  (X'01a2d609f2d27100a50f1e66464e71d9',X'01a2d609eddc728083fdc9a8a55948b4',X'01a2d609ede172f2b802a75a384c9b3d',@seed_time - INTERVAL 610 MINUTE),
  (X'01a2d609f2d373e1ac65e7b08ee6bf50',X'01a2d609edd47098aad9111a56a9dbcf',X'01a2d609edd876888ebb8fe101ee7786',@seed_time - INTERVAL 208 MINUTE),
  (X'01a2d609f2d477dbbb5fe7aa68af91cb',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609eddc728083fdc9a8a55948b4',@seed_time - INTERVAL 3007 MINUTE),
  (X'01a2d609f2d67799a924abba105a2750',X'01a2d609edce714ba7ed95b0ef8a8f91',X'01a2d609ede7775a809cbb9ad71a9956',@seed_time - INTERVAL 6274 MINUTE),
  (X'01a2d609f2d7762b86d64b22d0ebf954',X'01a2d609edcf755993a4f174eb820003',X'01a2d609edf875259dce5b1329ccd116',@seed_time - INTERVAL 1992 MINUTE),
  (X'01a2d609f2d876078643f395b635469a',X'01a2d609edd27035bd0f9cedfe8713da',X'01a2d609edf670b0a1d3d88cfbae1303',@seed_time - INTERVAL 1162 MINUTE);

INSERT INTO messages(id,message_sequence,conversation_id,sender_id,preview,content,created_at) VALUES
  (X'01a2d609f31b7486ad5e03eba25d9f41',3,X'01a2d609f2bd71dd95b7223e5a556da3',X'01a2d609edcc71aeb9ad416de5ad5f67','我上学期看过这篇，笔记要不',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef4974a099f4ca5456c5e0c9')),JSON_OBJECT('type','text','text','我上学期看过这篇，笔记要不')),@seed_time - INTERVAL 30 MINUTE),
  (X'01a2d609f31c7334a74cf0a867a6f561',4,X'01a2d609f2bd71dd95b7223e5a556da3',X'01a2d609eddc728083fdc9a8a55948b4','要！！谢谢',JSON_ARRAY(JSON_OBJECT('type','text','text','要！！谢谢')),@seed_time - INTERVAL 29 MINUTE),
  (X'01a2d609f31d71dcab4cba443e767112',5,X'01a2d609f2bd71dd95b7223e5a556da3',X'01a2d609eddc728083fdc9a8a55948b4','发站内就好',JSON_ARRAY(JSON_OBJECT('type','text','text','发站内就好')),@seed_time - INTERVAL 26 MINUTE),
  (X'01a2d609f31e72d693d879a0672112e9',6,X'01a2d609f2bd71dd95b7223e5a556da3',X'01a2d609edcc71aeb9ad416de5ad5f67','你明晚还缺人吗 我正好在四组团',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f1a271c8943fe9b6a6549d58')),JSON_OBJECT('type','text','text','你明晚还缺人吗 我正好在四组团')),@seed_time - INTERVAL 17 MINUTE),
  (X'01a2d609f31f76c1b2b2199bd1a40fb0',7,X'01a2d609f2bd71dd95b7223e5a556da3',X'01a2d609eddc728083fdc9a8a55948b4','缺的，七点可以吧？',JSON_ARRAY(JSON_OBJECT('type','text','text','缺的，七点可以吧？')),@seed_time - INTERVAL 11 MINUTE),
  (X'01a2d609f32071a5a2f3fb9dd6e5117f',1,X'01a2d609f2ca7323b2a0e726b7f61071',X'01a2d609edf17634a70e0189c7d72b6c','160行的话我带电脑来',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef4b7288a45f592e917938de')),JSON_OBJECT('type','text','text','160行的话我带电脑来')),@seed_time - INTERVAL 50 MINUTE),
  (X'01a2d609f3217331bf5e8c7319902f5f',2,X'01a2d609f2ca7323b2a0e726b7f61071',X'01a2d609edcd72a3bdfa8bde4bbb63fa','170吧，把我那根两米的线也给你',JSON_ARRAY(JSON_OBJECT('type','text','text','170吧，把我那根两米的线也给你')),@seed_time - INTERVAL 48 MINUTE),
  (X'01a2d609f322723aa40fa26f9a9c2f46',3,X'01a2d609f2ca7323b2a0e726b7f61071',X'01a2d609edf17634a70e0189c7d72b6c','你能搬下来不 我手里还有电脑',JSON_ARRAY(JSON_OBJECT('type','text','text','你能搬下来不 我手里还有电脑')),@seed_time - INTERVAL 41 MINUTE),
  (X'01a2d609f3237431b93f7531fc100b07',4,X'01a2d609f2ca7323b2a0e726b7f61071',X'01a2d609edcd72a3bdfa8bde4bbb63fa','找了个带车的，还没人接，我先拿件厚衣服裹一下',JSON_ARRAY(JSON_OBJECT('type','text','text','找了个带车的，还没人接，我先拿件厚衣服裹一下')),@seed_time - INTERVAL 32 MINUTE),
  (X'01a2d609f32574afa564f6dd7f0fe251',5,X'01a2d609f2ca7323b2a0e726b7f61071',X'01a2d609edf17634a70e0189c7d72b6c','我这边有露营车！实在不行我拖过去',JSON_ARRAY(JSON_OBJECT('type','text','text','我这边有露营车！实在不行我拖过去')),@seed_time - INTERVAL 19 MINUTE),
  (X'01a2d609f326732abb2a13c66d807807',1,X'01a2d609f2cb72b9a332e2c7b4ae402a',X'01a2d609edcd72a3bdfa8bde4bbb63fa','周四六点半南园门口碰头？',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef4f75a980d4f78fef899445')),JSON_OBJECT('type','text','text','周四六点半南园门口碰头？')),@seed_time - INTERVAL 39 MINUTE),
  (X'01a2d609f32775829377750579da5111',2,X'01a2d609f2cb72b9a332e2c7b4ae402a',X'01a2d609edd07742bfba8857867d0ebc','可能得七点，六点才下班',JSON_ARRAY(JSON_OBJECT('type','text','text','可能得七点，六点才下班')),@seed_time - INTERVAL 31 MINUTE),
  (X'01a2d609f328772799d55ec8a6fcad7a',3,X'01a2d609f2cb72b9a332e2c7b4ae402a',X'01a2d609edcd72a3bdfa8bde4bbb63fa','行，那个小碗菜我也想试下',JSON_ARRAY(JSON_OBJECT('type','text','text','行，那个小碗菜我也想试下')),@seed_time - INTERVAL 20 MINUTE),
  (X'01a2d609f329770da5f65869850c9c26',1,X'01a2d609f2cd72a8820c32a026565eb4',X'01a2d609edd37214b8d062bfb14b5198','货架管粗一点能扣上吗',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609eef474ab8a2c131445007e58')),JSON_OBJECT('type','text','text','货架管粗一点能扣上吗')),@seed_time - INTERVAL 135 MINUTE),
  (X'01a2d609f32a710b8a11c81a2d473684',2,X'01a2d609f2cd72a8820c32a026565eb4',X'01a2d609edcf755993a4f174eb820003','多粗',JSON_ARRAY(JSON_OBJECT('type','text','text','多粗')),@seed_time - INTERVAL 133 MINUTE),
  (X'01a2d609f32b70c39ea8a2aefdb24421',3,X'01a2d609f2cd72a8820c32a026565eb4',X'01a2d609edd37214b8d062bfb14b5198','比圆珠笔粗一点点',JSON_ARRAY(JSON_OBJECT('type','text','text','比圆珠笔粗一点点')),@seed_time - INTERVAL 129 MINUTE),
  (X'01a2d609f32c720faf30fd88132db3dd',4,X'01a2d609f2cd72a8820c32a026565eb4',X'01a2d609edcf755993a4f174eb820003','你直接骑来吧我给你装一下看看',JSON_ARRAY(JSON_OBJECT('type','text','text','你直接骑来吧我给你装一下看看')),@seed_time - INTERVAL 71 MINUTE),
  (X'01a2d609f32d72d3b799f53556605aa0',1,X'01a2d609f2ce71a7b7d0685456e6867e',X'01a2d609edf376199ccccd14d4d10cb6','是降到G吗',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef57704a8aa80c7791e665a5')),JSON_OBJECT('type','text','text','是降到G吗')),@seed_time - INTERVAL 432 MINUTE),
  (X'01a2d609f32e73a5aa583838f2ea38ac',2,X'01a2d609f2ce71a7b7d0685456e6867e',X'01a2d609edeb70b1b5e5a682e61e16bd','我把谱子拿出来看下',JSON_ARRAY(JSON_OBJECT('type','text','text','我把谱子拿出来看下')),@seed_time - INTERVAL 423 MINUTE),
  (X'01a2d609f330739b8bcc82cb1bda6c44',3,X'01a2d609f2ce71a7b7d0685456e6867e',X'01a2d609edeb70b1b5e5a682e61e16bd','对，G，间奏有一段是我自己加的',JSON_ARRAY(JSON_OBJECT('type','text','text','对，G，间奏有一段是我自己加的')),@seed_time - INTERVAL 410 MINUTE),
  (X'01a2d609f331716c9ab6ec84d4bf1753',4,X'01a2d609f2ce71a7b7d0685456e6867e',X'01a2d609edf376199ccccd14d4d10cb6','好，周五几点排',JSON_ARRAY(JSON_OBJECT('type','text','text','好，周五几点排')),@seed_time - INTERVAL 371 MINUTE),
  (X'01a2d609f332739ebb61d01220e19fc8',5,X'01a2d609f2ce71a7b7d0685456e6867e',X'01a2d609edeb70b1b5e5a682e61e16bd','晚上七点，老地方',JSON_ARRAY(JSON_OBJECT('type','text','text','晚上七点，老地方')),@seed_time - INTERVAL 285 MINUTE),
  (X'01a2d609f33374909084fb30c2c627f2',1,X'01a2d609f2cf77378d666d7868bed49f',X'01a2d609edf275dfb36a93820924b262','我想了下还是早点出发吧，真怕赶不上',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef4e73fb9e213e6ddd694149')),JSON_OBJECT('type','text','text','我想了下还是早点出发吧，真怕赶不上')),@seed_time - INTERVAL 109 MINUTE),
  (X'01a2d609f33477f09657c10f51f06a07',2,X'01a2d609f2cf77378d666d7868bed49f',X'01a2d609edec74b9bb90068f7afd5af8','嗯嗯 我再问问别人',JSON_ARRAY(JSON_OBJECT('type','text','text','嗯嗯 我再问问别人')),@seed_time - INTERVAL 93 MINUTE),
  (X'01a2d609f335767dacca7cc7174ea2b9',1,X'01a2d609f2d070b0a6a410042fb1daf6',X'01a2d609edf771faa10fda5c8cf474ff','拼车还有空吗，我一个双肩包',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef4e73fb9e213e6ddd694149')),JSON_OBJECT('type','text','text','拼车还有空吗，我一个双肩包')),@seed_time - INTERVAL 81 MINUTE),
  (X'01a2d609f337717d8ee1603fe044f45e',2,X'01a2d609f2d070b0a6a410042fb1daf6',X'01a2d609edec74b9bb90068f7afd5af8','刚好最后一个，周六五点五十门口碰吧',JSON_ARRAY(JSON_OBJECT('type','text','text','刚好最后一个，周六五点五十门口碰吧')),@seed_time - INTERVAL 77 MINUTE),
  (X'01a2d609f338750f817dd1a312e70978',3,X'01a2d609f2d070b0a6a410042fb1daf6',X'01a2d609edf771faa10fda5c8cf474ff','好！我定三个闹钟',JSON_ARRAY(JSON_OBJECT('type','text','text','好！我定三个闹钟')),@seed_time - INTERVAL 63 MINUTE),
  (X'01a2d609f33970f485fbbed238943df4',1,X'01a2d609f2d1726d9f21c2c24f96f471',X'01a2d609edd37214b8d062bfb14b5198','借一天需要押金吗',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef7574699655ed05f548a544')),JSON_OBJECT('type','text','text','借一天需要押金吗')),@seed_time - INTERVAL 8191 MINUTE),
  (X'01a2d609f33a750987762fdeb0c44ce6',2,X'01a2d609f2d1726d9f21c2c24f96f471',X'01a2d609edd673e8a202672e6bb973e3','不用，到时候来登记下，轮子有点偏',JSON_ARRAY(JSON_OBJECT('type','text','text','不用，到时候来登记下，轮子有点偏')),@seed_time - INTERVAL 8150 MINUTE),
  (X'01a2d609f33b7369ae3042e22837b15e',3,X'01a2d609f2d1726d9f21c2c24f96f471',X'01a2d609edd37214b8d062bfb14b5198','好的好的人在宿舍，十分钟到',JSON_ARRAY(JSON_OBJECT('type','text','text','好的好的人在宿舍，十分钟到')),@seed_time - INTERVAL 8075 MINUTE),
  (X'01a2d609f33c72b2a425eb5fd24d4b74',1,X'01a2d609f2d27100a50f1e66464e71d9',X'01a2d609ede172f2b802a75a384c9b3d','所以最后差多少',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef60716a818cebf21334a1c6')),JSON_OBJECT('type','text','text','所以最后差多少')),@seed_time - INTERVAL 610 MINUTE),
  (X'01a2d609f33d747397fa2e957ee31293',2,X'01a2d609f2d27100a50f1e66464e71d9',X'01a2d609eddc728083fdc9a8a55948b4','不到一个点。我把那几个参数发你？',JSON_ARRAY(JSON_OBJECT('type','text','text','不到一个点。我把那几个参数发你？')),@seed_time - INTERVAL 598 MINUTE),
  (X'01a2d609f33e7032875adb8ed529a833',3,X'01a2d609f2d27100a50f1e66464e71d9',X'01a2d609ede172f2b802a75a384c9b3d','来，我看看我是不是也忘关了',JSON_ARRAY(JSON_OBJECT('type','text','text','来，我看看我是不是也忘关了')),@seed_time - INTERVAL 517 MINUTE),
  (X'01a2d609f33f7481985ff242936c6ef8',1,X'01a2d609f2d373e1ac65e7b08ee6bf50',X'01a2d609edd876888ebb8fe101ee7786','在四组团哪个门呀',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609eee076b4846fcdb152c6514d')),JSON_OBJECT('type','text','text','在四组团哪个门呀')),@seed_time - INTERVAL 208 MINUTE),
  (X'01a2d609f34072bb86ed83761273bca6',2,X'01a2d609f2d373e1ac65e7b08ee6bf50',X'01a2d609edd47098aad9111a56a9dbcf','靠食堂那个，到了喊我',JSON_ARRAY(JSON_OBJECT('type','text','text','靠食堂那个，到了喊我')),@seed_time - INTERVAL 207 MINUTE),
  (X'01a2d609f342723e9b7c8a7c5e140340',3,X'01a2d609f2d373e1ac65e7b08ee6bf50',X'01a2d609edd876888ebb8fe101ee7786','到啦 灰帽子',JSON_ARRAY(JSON_OBJECT('type','text','text','到啦 灰帽子')),@seed_time - INTERVAL 192 MINUTE),
  (X'01a2d609f343718486ebb1e368b1b3ba',4,X'01a2d609f2d373e1ac65e7b08ee6bf50',X'01a2d609edd47098aad9111a56a9dbcf','看到你了',JSON_ARRAY(JSON_OBJECT('type','text','text','看到你了')),@seed_time - INTERVAL 189 MINUTE),
  (X'01a2d609f34470bd8df0160e2a5201f5',1,X'01a2d609f2d477dbbb5fe7aa68af91cb',X'01a2d609eddc728083fdc9a8a55948b4','事务这一章我有份复习提纲，周末可以一起看',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef6b7695bb360648ba2726db')),JSON_OBJECT('type','text','text','事务这一章我有份复习提纲，周末可以一起看')),@seed_time - INTERVAL 3007 MINUTE),
  (X'01a2d609f34572929251c4f595b6d538',2,X'01a2d609f2d477dbbb5fe7aa68af91cb',X'01a2d609edcb772e9ce66bd8403ac105','周末要交报告 想这两天先过完',JSON_ARRAY(JSON_OBJECT('type','text','text','周末要交报告 想这两天先过完')),@seed_time - INTERVAL 2934 MINUTE),
  (X'01a2d609f346748ea7d62d5afff8c799',3,X'01a2d609f2d477dbbb5fe7aa68af91cb',X'01a2d609eddc728083fdc9a8a55948b4','我还是先点了申请，你要是找到更早的就选别人',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f1ba7420bad6913ed7236e93')),JSON_OBJECT('type','text','text','我还是先点了申请，你要是找到更早的就选别人')),@seed_time - INTERVAL 2759 MINUTE),
  (X'01a2d609f347749ca3c5a885f3ac0d8d',4,X'01a2d609f2d477dbbb5fe7aa68af91cb',X'01a2d609edcb772e9ce66bd8403ac105','约到梁帆了！谢谢你',JSON_ARRAY(JSON_OBJECT('type','text','text','约到梁帆了！谢谢你')),@seed_time - INTERVAL 2673 MINUTE),
  (X'01a2d609f348728c9dcd9db64c27bf82',5,X'01a2d609f2d477dbbb5fe7aa68af91cb',X'01a2d609eddc728083fdc9a8a55948b4','ok，那我也可以安心睡懒觉了',JSON_ARRAY(JSON_OBJECT('type','text','text','ok，那我也可以安心睡懒觉了')),@seed_time - INTERVAL 2634 MINUTE),
  (X'01a2d609f349723082c65e867066c8c4',1,X'01a2d609f2d67799a924abba105a2750',X'01a2d609ede7775a809cbb9ad71a9956','我可以提早去扮演一下迟到',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef7375d6832a8a7d054ed8b3')),JSON_OBJECT('type','text','text','我可以提早去扮演一下迟到')),@seed_time - INTERVAL 6274 MINUTE),
  (X'01a2d609f34b707a9afc648bab2f67a6',2,X'01a2d609f2d67799a924abba105a2750',X'01a2d609edce714ba7ed95b0ef8a8f91','哈哈哈好 你穿上次那件黄色卫衣就行',JSON_ARRAY(JSON_OBJECT('type','text','text','哈哈哈好 你穿上次那件黄色卫衣就行')),@seed_time - INTERVAL 6262 MINUTE),
  (X'01a2d609f34c75db934b2304ce9042a6',3,X'01a2d609f2d67799a924abba105a2750',X'01a2d609ede7775a809cbb9ad71a9956','行，我还带个包子',JSON_ARRAY(JSON_OBJECT('type','text','text','行，我还带个包子')),@seed_time - INTERVAL 6207 MINUTE),
  (X'01a2d609f34d748eb276281f999fb366',1,X'01a2d609f2d7762b86d64b22d0ebf954',X'01a2d609edcf755993a4f174eb820003','周日那场有多余的拍吗',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef677690a73b98bc0ab08491')),JSON_OBJECT('type','text','text','周日那场有多余的拍吗')),@seed_time - INTERVAL 1992 MINUTE),
  (X'01a2d609f34e76c0bd03c6fea68a3544',2,X'01a2d609f2d7762b86d64b22d0ebf954',X'01a2d609edf875259dce5b1329ccd116','能借到一把，拍柄有点细',JSON_ARRAY(JSON_OBJECT('type','text','text','能借到一把，拍柄有点细')),@seed_time - INTERVAL 1973 MINUTE),
  (X'01a2d609f34f730d81ecafe68ddc1487',3,X'01a2d609f2d7762b86d64b22d0ebf954',X'01a2d609edcf755993a4f174eb820003','没事我带手胶',JSON_ARRAY(JSON_OBJECT('type','text','text','没事我带手胶')),@seed_time - INTERVAL 1968 MINUTE),
  (X'01a2d609f35072e5811712baee2fd2cb',1,X'01a2d609f2d876078643f395b635469a',X'01a2d609edd27035bd0f9cedfe8713da','你是不是也坐二号线听到的',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef6177659b0a48ac929db900')),JSON_OBJECT('type','text','text','你是不是也坐二号线听到的')),@seed_time - INTERVAL 1162 MINUTE),
  (X'01a2d609f35170798c82627ee3d8a38b',2,X'01a2d609f2d876078643f395b635469a',X'01a2d609edf670b0a1d3d88cfbae1303','对，到元通的时候',JSON_ARRAY(JSON_OBJECT('type','text','text','对，到元通的时候')),@seed_time - INTERVAL 1144 MINUTE),
  (X'01a2d609f35271a0bfb6fd8728ebb74e',3,X'01a2d609f2d876078643f395b635469a',X'01a2d609edd27035bd0f9cedfe8713da','我上次在学则路听到有人说家乡话，硬是跟人聊了两站',JSON_ARRAY(JSON_OBJECT('type','text','text','我上次在学则路听到有人说家乡话，硬是跟人聊了两站')),@seed_time - INTERVAL 1079 MINUTE),
  (X'01a2d609f35374309ed120860b4d63eb',4,X'01a2d609f2ba752280ba5490a3dba20b',X'01a2d609edcb772e9ce66bd8403ac105','选你了！在哪儿见？',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f1ba7420bad6913ed7236e93')),JSON_OBJECT('type','text','text','选你了！在哪儿见？')),@seed_time - INTERVAL 2620 MINUTE),
  (X'01a2d609f355700ca5e5ef8835e4a77a',5,X'01a2d609f2ba752280ba5490a3dba20b',X'01a2d609edcc71aeb9ad416de5ad5f67','杜厦三楼，坐电梯上来往左走',JSON_ARRAY(JSON_OBJECT('type','text','text','杜厦三楼，坐电梯上来往左走')),@seed_time - INTERVAL 2616 MINUTE),
  (X'01a2d609f356776daf8d676f8f571a1a',6,X'01a2d609f2ba752280ba5490a3dba20b',X'01a2d609edcb772e9ce66bd8403ac105','我好像到另一头了，你出来接一下我😭',JSON_ARRAY(JSON_OBJECT('type','text','text','我好像到另一头了，你出来接一下我😭')),@seed_time - INTERVAL 1950 MINUTE),
  (X'01a2d609f3577338ab859dee833c5d09',7,X'01a2d609f2ba752280ba5490a3dba20b',X'01a2d609edcc71aeb9ad416de5ad5f67','你别动，我看到你了',JSON_ARRAY(JSON_OBJECT('type','text','text','你别动，我看到你了')),@seed_time - INTERVAL 1947 MINUTE),
  (X'01a2d609f35870c6a8a2130ae853db4a',8,X'01a2d609f2ba752280ba5490a3dba20b',X'01a2d609edcc71aeb9ad416de5ad5f67','刚把投屏的退回了，缺教室号。那两间投影型号不一样',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f1bd746fb5413d91ff37926b')),JSON_OBJECT('type','text','text','刚把投屏的退回了，缺教室号。那两间投影型号不一样')),@seed_time - INTERVAL 478 MINUTE),
  (X'01a2d609f359778b9ddb7e8388b1fe48',9,X'01a2d609f2ba752280ba5490a3dba20b',X'01a2d609edcb772e9ce66bd8403ac105','我记得是靠楼梯的，等下路过我再看一眼',JSON_ARRAY(JSON_OBJECT('type','text','text','我记得是靠楼梯的，等下路过我再看一眼')),@seed_time - INTERVAL 463 MINUTE),
  (X'01a2d609f35a7482b57f5a0397ec3d8d',10,X'01a2d609f2ba752280ba5490a3dba20b',X'01a2d609edcc71aeb9ad416de5ad5f67','刚那三本都拿到了吧，别忘了点个确认哈',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f1447376af14306dab6659d3')),JSON_OBJECT('type','text','text','刚那三本都拿到了吧，别忘了点个确认哈')),@seed_time - INTERVAL 2 HOUR),
  (X'01a2d609f35b7159816bd7f4ae186f4a',11,X'01a2d609f2ba752280ba5490a3dba20b',X'01a2d609edcc71aeb9ad416de5ad5f67','如果是进门左手边那间就不用再跑了，我刚下课可以去核一下',JSON_ARRAY(JSON_OBJECT('type','text','text','如果是进门左手边那间就不用再跑了，我刚下课可以去核一下')),@seed_time - INTERVAL 28 MINUTE),
  (X'01a2d609f35d72a28c972dbc32a5457b',4,X'01a2d609f2c5732eaa82f5681479dad5',X'01a2d609edd47098aad9111a56a9dbcf','箱子拉杆卡的时候按住中间那个钮再往下压一次就好了',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef5370ce88aa7e11ba670b17')),JSON_OBJECT('type','text','text','箱子拉杆卡的时候按住中间那个钮再往下压一次就好了')),@seed_time - INTERVAL 294 MINUTE),
  (X'01a2d609f35e729e80c8617300fa3415',5,X'01a2d609f2c5732eaa82f5681479dad5',X'01a2d609edcb772e9ce66bd8403ac105','好 我带两本书试下，晚饭前能到吗',JSON_ARRAY(JSON_OBJECT('type','text','text','好 我带两本书试下，晚饭前能到吗')),@seed_time - INTERVAL 290 MINUTE),
  (X'01a2d609f35f702fb783293b38edd26e',6,X'01a2d609f2c5732eaa82f5681479dad5',X'01a2d609edd47098aad9111a56a9dbcf','能，称一下重量再拿给你',JSON_ARRAY(JSON_OBJECT('type','text','text','能，称一下重量再拿给你')),@seed_time - INTERVAL 280 MINUTE),
  (X'01a2d609f360763aaf157515fbe48ec0',5,X'01a2d609f2c073c68949c1f837a038cf',X'01a2d609eded710888559b5ce85556d8','卡里是两个文件，名字不一样，听一下 harmony 那个？',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f1be7163b313aa30dde5b1d2')),JSON_OBJECT('type','text','text','卡里是两个文件，名字不一样，听一下 harmony 那个？')),@seed_time - INTERVAL 122 MINUTE),
  (X'01a2d609f361719798b320c14241fe48',6,X'01a2d609f2c073c68949c1f837a038cf',X'01a2d609edeb70b1b5e5a682e61e16bd','我这边听起来是同一个声音，可能导出的时候都没静音主唱。',JSON_ARRAY(JSON_OBJECT('type','text','text','我这边听起来是同一个声音，可能导出的时候都没静音主唱。')),@seed_time - INTERVAL 91 MINUTE),
  (X'01a2d609f3627296b1859174d78754af',7,X'01a2d609f2c073c68949c1f837a038cf',X'01a2d609eded710888559b5ce85556d8','我留着原工程，回去再听一次。',JSON_ARRAY(JSON_OBJECT('type','text','text','我留着原工程，回去再听一次。')),@seed_time - INTERVAL 75 MINUTE),
  (X'01a2d609f36374c49e2a5e795ffb4db8',4,X'01a2d609f2c1752b91460029148b46bb',X'01a2d609edec74b9bb90068f7afd5af8','手环插上没反应，你出之前还能正常充吗？',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef697259bb8efd801faa4ce6')),JSON_OBJECT('type','text','text','手环插上没反应，你出之前还能正常充吗？')),@seed_time - INTERVAL 12 MINUTE),
  (X'01a2d609f36472e69743dae5ffdf95be',5,X'01a2d609f2c1752b91460029148b46bb',X'01a2d609edee72fe9b4d9564a7f6437b','可以的，你先试下我那根备用线，晚上带给你。',JSON_ARRAY(JSON_OBJECT('type','text','text','可以的，你先试下我那根备用线，晚上带给你。')),@seed_time - INTERVAL 8 MINUTE);

INSERT INTO conversations(id,user_a_id,user_b_id,created_at) VALUES
  (X'01a2d609f2d971c4a35baf52ae00b958',X'01a2d609edd775b38f1747b47a948533',X'01a2d609edec74b9bb90068f7afd5af8',@seed_time - INTERVAL 3 MINUTE),
  (X'01a2d609f2da7654826d184f7c025abc',X'01a2d609edce714ba7ed95b0ef8a8f91',X'01a2d609edde715a9a8ade6de8934529',@seed_time - INTERVAL 13 MINUTE),
  (X'01a2d609f2db7439ad41ced24364ca29',X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609edd9772b90eadd8dfd74d9fb',@seed_time - INTERVAL 7 MINUTE),
  (X'01a2d609f2dc7708bdb399b6a72eb89e',X'01a2d609edd27035bd0f9cedfe8713da',X'01a2d609eded710888559b5ce85556d8',@seed_time - INTERVAL 62 MINUTE),
  (X'01a2d609f2dd765e938e5c0efdbc9097',X'01a2d609edcf755993a4f174eb820003',X'01a2d609ede172f2b802a75a384c9b3d',@seed_time - INTERVAL 22 MINUTE),
  (X'01a2d609f2df725a8f70a4e728e96dff',X'01a2d609edd9772b90eadd8dfd74d9fb',X'01a2d609edf275dfb36a93820924b262',@seed_time - INTERVAL 141 MINUTE),
  (X'01a2d609f2e070cdb4e5a7adc7fa6c3e',X'01a2d609edd07742bfba8857867d0ebc',X'01a2d609edf5740b8c1f54501073fcfd',@seed_time - INTERVAL 90 MINUTE),
  (X'01a2d609f2e17560a38ec43d240f81d3',X'01a2d609eddc728083fdc9a8a55948b4',X'01a2d609edee72fe9b4d9564a7f6437b',@seed_time - INTERVAL 24 MINUTE);

INSERT INTO messages(id,message_sequence,conversation_id,sender_id,preview,content,created_at) VALUES
  (X'01a2d609f3657630bf2d527b724e54e3',1,X'01a2d609f2d971c4a35baf52ae00b958',X'01a2d609edd775b38f1747b47a948533','去年那个录屏我找到了',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef7870af94a3ddc6d929582f')),JSON_OBJECT('type','text','text','去年那个录屏我找到了')),@seed_time - INTERVAL 3 MINUTE),
  (X'01a2d609f366766bb2c9e0d5b72dcaed',2,X'01a2d609f2d971c4a35baf52ae00b958',X'01a2d609edec74b9bb90068f7afd5af8','有网页版的嘛',JSON_ARRAY(JSON_OBJECT('type','text','text','有网页版的嘛')),@seed_time - INTERVAL 2 MINUTE),
  (X'01a2d609f368709ba60aec4094ff6d08',3,X'01a2d609f2d971c4a35baf52ae00b958',X'01a2d609edd775b38f1747b47a948533','网页早关了',JSON_ARRAY(JSON_OBJECT('type','text','text','网页早关了')),@seed_time - INTERVAL 2 MINUTE),
  (X'01a2d609f369768696bf89b7daf3b67d',4,X'01a2d609f2d971c4a35baf52ae00b958',X'01a2d609edec74b9bb90068f7afd5af8','我们也在找电脑试，助教那边显示不全',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f1bf75c08e935b8dad03c3e3')),JSON_OBJECT('type','text','text','我们也在找电脑试，助教那边显示不全')),@seed_time - INTERVAL 1 MINUTE),
  (X'01a2d609f36a7399b2620b70fbfb4799',1,X'01a2d609f2da7654826d184f7c025abc',X'01a2d609edce714ba7ed95b0ef8a8f91','蜂鸟那篇今晚能给我不',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef79712d8dfea657dfd3405a')),JSON_OBJECT('type','text','text','蜂鸟那篇今晚能给我不')),@seed_time - INTERVAL 13 MINUTE),
  (X'01a2d609f36b73c0859e1c006f096950',2,X'01a2d609f2da7654826d184f7c025abc',X'01a2d609edde715a9a8ade6de8934529','能 晚一点哈',JSON_ARRAY(JSON_OBJECT('type','text','text','能 晚一点哈')),@seed_time - INTERVAL 11 MINUTE),
  (X'01a2d609f36c7179b847e40ee0d6a90d',3,X'01a2d609f2da7654826d184f7c025abc',X'01a2d609edce714ba7ed95b0ef8a8f91','明早十点之前都行',JSON_ARRAY(JSON_OBJECT('type','text','text','明早十点之前都行')),@seed_time - INTERVAL 9 MINUTE),
  (X'01a2d609f36d728a8648dad0c9ec0443',4,X'01a2d609f2da7654826d184f7c025abc',X'01a2d609edde715a9a8ade6de8934529','好 我再找个人看下',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f1c075c1ab61371d6b079277')),JSON_OBJECT('type','text','text','好 我再找个人看下')),@seed_time - INTERVAL 6 MINUTE),
  (X'01a2d609f36e7552a668e7d3653f12de',1,X'01a2d609f2db7439ad41ced24364ca29',X'01a2d609edcc71aeb9ad416de5ad5f67','教室有转接头吗',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f1c17133863e35b16e30b298')),JSON_OBJECT('type','text','text','教室有转接头吗')),@seed_time - INTERVAL 7 MINUTE),
  (X'01a2d609f36f73ffb1909ae36cb68d2f',2,X'01a2d609f2db7439ad41ced24364ca29',X'01a2d609edd9772b90eadd8dfd74d9fb','我带',JSON_ARRAY(JSON_OBJECT('type','text','text','我带')),@seed_time - INTERVAL 6 MINUTE),
  (X'01a2d609f370738e8eadd9075a7a7ba0',3,X'01a2d609f2db7439ad41ced24364ca29',X'01a2d609edcc71aeb9ad416de5ad5f67','需要我带转接头吗',JSON_ARRAY(JSON_OBJECT('type','text','text','需要我带转接头吗')),@seed_time - INTERVAL 5 MINUTE),
  (X'01a2d609f37273ae8d8ff26ca0c2f446',4,X'01a2d609f2db7439ad41ced24364ca29',X'01a2d609edd9772b90eadd8dfd74d9fb','保险起见也带一下吧',JSON_ARRAY(JSON_OBJECT('type','text','text','保险起见也带一下吧')),@seed_time - INTERVAL 3 MINUTE),
  (X'01a2d609f3737270a88de2ff0554752b',1,X'01a2d609f2dc7708bdb399b6a72eb89e',X'01a2d609edd27035bd0f9cedfe8713da','是后面那个男声吗',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f1c37609bb24dfc03edc2e8f')),JSON_OBJECT('type','text','text','是后面那个男声吗')),@seed_time - INTERVAL 62 MINUTE),
  (X'01a2d609f37470aca5f6b68f46245a4a',2,X'01a2d609f2dc7708bdb399b6a72eb89e',X'01a2d609eded710888559b5ce85556d8','嗯嗯',JSON_ARRAY(JSON_OBJECT('type','text','text','嗯嗯')),@seed_time - INTERVAL 54 MINUTE),
  (X'01a2d609f3757557b5542b611ed94f2f',3,X'01a2d609f2dc7708bdb399b6a72eb89e',X'01a2d609edd27035bd0f9cedfe8713da','前面有原片吗 感觉你这降噪开太大了',JSON_ARRAY(JSON_OBJECT('type','text','text','前面有原片吗 感觉你这降噪开太大了')),@seed_time - INTERVAL 49 MINUTE),
  (X'01a2d609f37673c4bbd0064363e9299f',4,X'01a2d609f2dc7708bdb399b6a72eb89e',X'01a2d609eded710888559b5ce85556d8','等下我给你传',JSON_ARRAY(JSON_OBJECT('type','text','text','等下我给你传')),@seed_time - INTERVAL 37 MINUTE),
  (X'01a2d609f37876dc8107b52b265a669c',1,X'01a2d609f2dd765e938e5c0efdbc9097',X'01a2d609edcf755993a4f174eb820003','断在电机哪一头？',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef8070a9981736c0e35bcd76')),JSON_OBJECT('type','text','text','断在电机哪一头？')),@seed_time - INTERVAL 22 MINUTE),
  (X'01a2d609f379775d9d560f9fd409678f',2,X'01a2d609f2dd765e938e5c0efdbc9097',X'01a2d609ede172f2b802a75a384c9b3d','电机上的小铜片还在，线掉了',JSON_ARRAY(JSON_OBJECT('type','text','text','电机上的小铜片还在，线掉了')),@seed_time - INTERVAL 19 MINUTE),
  (X'01a2d609f37a75a4aef0932cbb77ebd8',3,X'01a2d609f2dd765e938e5c0efdbc9097',X'01a2d609edcf755993a4f174eb820003','我点申请了，明天中午北门见？',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f1c477538d6e30db109a07f6')),JSON_OBJECT('type','text','text','我点申请了，明天中午北门见？')),@seed_time - INTERVAL 11 MINUTE),
  (X'01a2d609f37b7172920135d6a87cbf82',4,X'01a2d609f2dd765e938e5c0efdbc9097',X'01a2d609ede172f2b802a75a384c9b3d','好 我十二点十分下课',JSON_ARRAY(JSON_OBJECT('type','text','text','好 我十二点十分下课')),@seed_time - INTERVAL 7 MINUTE),
  (X'01a2d609f37c74cfab3805cda5754dbd',1,X'01a2d609f2df725a8f70a4e728e96dff',X'01a2d609edf275dfb36a93820924b262','周三还读这篇吗',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef8374ac9e548a3a605663af')),JSON_OBJECT('type','text','text','周三还读这篇吗')),@seed_time - INTERVAL 141 MINUTE),
  (X'01a2d609f37d74bb8083eaf13f0ff09a',2,X'01a2d609f2df725a8f70a4e728e96dff',X'01a2d609edd9772b90eadd8dfd74d9fb','读 前半小时聊这个',JSON_ARRAY(JSON_OBJECT('type','text','text','读 前半小时聊这个')),@seed_time - INTERVAL 129 MINUTE),
  (X'01a2d609f37e73de973d25b27833c31e',3,X'01a2d609f2df725a8f70a4e728e96dff',X'01a2d609edf275dfb36a93820924b262','有线上吗',JSON_ARRAY(JSON_OBJECT('type','text','text','有线上吗')),@seed_time - INTERVAL 115 MINUTE),
  (X'01a2d609f37f756dafa63990deeaec7d',4,X'01a2d609f2df725a8f70a4e728e96dff',X'01a2d609edd9772b90eadd8dfd74d9fb','有 到时候发你会议号',JSON_ARRAY(JSON_OBJECT('type','text','text','有 到时候发你会议号')),@seed_time - INTERVAL 78 MINUTE),
  (X'01a2d609f380747a8e5ab52f2700af42',1,X'01a2d609f2e070cdb4e5a7adc7fa6c3e',X'01a2d609edf5740b8c1f54501073fcfd','你们组也挑的鲨鱼吗',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef7c72c2b51493e454d8b9bb')),JSON_OBJECT('type','text','text','你们组也挑的鲨鱼吗')),@seed_time - INTERVAL 90 MINUTE),
  (X'01a2d609f38270138e0eccfb404c7736',2,X'01a2d609f2e070cdb4e5a7adc7fa6c3e',X'01a2d609edd07742bfba8857867d0ebc','嗯嗯，周三讲 你们呢',JSON_ARRAY(JSON_OBJECT('type','text','text','嗯嗯，周三讲 你们呢')),@seed_time - INTERVAL 71 MINUTE),
  (X'01a2d609f3837235a931b187ef001054',3,X'01a2d609f2e070cdb4e5a7adc7fa6c3e',X'01a2d609edf5740b8c1f54501073fcfd','周五，我们组换成别的了',JSON_ARRAY(JSON_OBJECT('type','text','text','周五，我们组换成别的了')),@seed_time - INTERVAL 53 MINUTE),
  (X'01a2d609f3847730b6b03517a214956c',4,X'01a2d609f2e070cdb4e5a7adc7fa6c3e',X'01a2d609edd07742bfba8857867d0ebc','那还好 我们展板已经印了，生怕撞话题',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f1c873e68fc6a27b1d2e9e5b')),JSON_OBJECT('type','text','text','那还好 我们展板已经印了，生怕撞话题')),@seed_time - INTERVAL 30 MINUTE),
  (X'01a2d609f38577a296684b8e3862ff16',1,X'01a2d609f2e17560a38ec43d240f81d3',X'01a2d609edee72fe9b4d9564a7f6437b','https://github.com/vanwayplus/open_solved_jepa 我跑的是这里面的默认配置',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609ef7b70ecb14f9f43d3673e3b')),JSON_OBJECT('type','text','text','https://github.com/vanwayplus/open_solved_jepa 我跑的是这里面的默认配置')),@seed_time - INTERVAL 24 MINUTE),
  (X'01a2d609f3867191841fae31110438de',2,X'01a2d609f2e17560a38ec43d240f81d3',X'01a2d609eddc728083fdc9a8a55948b4','那咱俩跑的是同一个，官方和这个仓库分开的',JSON_ARRAY(JSON_OBJECT('type','text','text','那咱俩跑的是同一个，官方和这个仓库分开的')),@seed_time - INTERVAL 20 MINUTE),
  (X'01a2d609f38770a6b626a5530ae65c2e',3,X'01a2d609f2e17560a38ec43d240f81d3',X'01a2d609edee72fe9b4d9564a7f6437b','你最后换到官方的了没',JSON_ARRAY(JSON_OBJECT('type','text','text','你最后换到官方的了没')),@seed_time - INTERVAL 11 MINUTE),
  (X'01a2d609f38876618534f11422a5fc7c',4,X'01a2d609f2e17560a38ec43d240f81d3',X'01a2d609eddc728083fdc9a8a55948b4','还没 先把组会讲完',JSON_ARRAY(JSON_OBJECT('type','text','text','还没 先把组会讲完')),@seed_time - INTERVAL 8 MINUTE);

INSERT INTO conversations(id,user_a_id,user_b_id,created_at) VALUES
  (X'01a2d609f2e273e99ed9ea57dd885e3b',X'01a2d609edd775b38f1747b47a948533',X'01a2d609ede172f2b802a75a384c9b3d',@seed_time - INTERVAL 7 MINUTE),
  (X'01a2d609f2e370ac9378bfb87afeb80f',X'01a2d609eddc728083fdc9a8a55948b4',X'01a2d609edeb70b1b5e5a682e61e16bd',@seed_time - INTERVAL 15 MINUTE),
  (X'01a2d609f2e47796897b2a7e280a4d2b',X'01a2d609edd577429fc65b0d484354fd',X'01a2d609edf5740b8c1f54501073fcfd',@seed_time - INTERVAL 3 MINUTE);

INSERT INTO messages(id,message_sequence,conversation_id,sender_id,preview,content,created_at) VALUES
  (X'01a2d609f389764dacdba4e7fbbf3dea',1,X'01a2d609f2e273e99ed9ea57dd885e3b',X'01a2d609ede172f2b802a75a384c9b3d','原速我也没找到',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609efa37699bf9a4ec2b1ea220b')),JSON_OBJECT('type','text','text','原速我也没找到')),@seed_time - INTERVAL 7 MINUTE),
  (X'01a2d609f38a73dbaa69023640fa4323',2,X'01a2d609f2e273e99ed9ea57dd885e3b',X'01a2d609edd775b38f1747b47a948533','没事没事 我明天先拍自己的',JSON_ARRAY(JSON_OBJECT('type','text','text','没事没事 我明天先拍自己的')),@seed_time - INTERVAL 6 MINUTE),
  (X'01a2d609f38c72769d0a47da541ffc20',3,X'01a2d609f2e273e99ed9ea57dd885e3b',X'01a2d609ede172f2b802a75a384c9b3d','支架还要不 我有',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f1ca7506ac8db818c420acbf')),JSON_OBJECT('type','text','text','支架还要不 我有')),@seed_time - INTERVAL 4 MINUTE),
  (X'01a2d609f38d7680ba7706c581aa3612',4,X'01a2d609f2e273e99ed9ea57dd885e3b',X'01a2d609edd775b38f1747b47a948533','要的！！',JSON_ARRAY(JSON_OBJECT('type','text','text','要的！！')),@seed_time - INTERVAL 2 MINUTE),
  (X'01a2d609f38e7008b05cf7fe66a874b6',1,X'01a2d609f2e370ac9378bfb87afeb80f',X'01a2d609eddc728083fdc9a8a55948b4','你排练还缺翻谱的吗',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f1cb77098b792b6a827254b4')),JSON_OBJECT('type','text','text','你排练还缺翻谱的吗')),@seed_time - INTERVAL 15 MINUTE),
  (X'01a2d609f38f755081a2f4ebb01372f4',2,X'01a2d609f2e370ac9378bfb87afeb80f',X'01a2d609edeb70b1b5e5a682e61e16bd','缺！',JSON_ARRAY(JSON_OBJECT('type','text','text','缺！')),@seed_time - INTERVAL 12 MINUTE),
  (X'01a2d609f390719292476d7f90e89543',3,X'01a2d609f2e370ac9378bfb87afeb80f',X'01a2d609eddc728083fdc9a8a55948b4','几点到呀',JSON_ARRAY(JSON_OBJECT('type','task','taskId',BIN_TO_UUID(X'01a2d609f1cb77098b792b6a827254b4')),JSON_OBJECT('type','text','text','几点到呀')),@seed_time - INTERVAL 10 MINUTE),
  (X'01a2d609f391703694822498f5c9c037',4,X'01a2d609f2e370ac9378bfb87afeb80f',X'01a2d609edeb70b1b5e5a682e61e16bd','下午三点 你方便吗',JSON_ARRAY(JSON_OBJECT('type','text','text','下午三点 你方便吗')),@seed_time - INTERVAL 7 MINUTE),
  (X'01a2d609f39270d2b646fa102fb2ec8f',1,X'01a2d609f2e47796897b2a7e280a4d2b',X'01a2d609edd577429fc65b0d484354fd','是民诉吗 里面应该有两张订一起的卷子',JSON_ARRAY(JSON_OBJECT('type','post','postId',BIN_TO_UUID(X'01a2d609efab71819c01e5c245a70048')),JSON_OBJECT('type','text','text','是民诉吗 里面应该有两张订一起的卷子')),@seed_time - INTERVAL 3 MINUTE),
  (X'01a2d609f39471da90e20ad188938a39',2,X'01a2d609f2e47796897b2a7e280a4d2b',X'01a2d609edf5740b8c1f54501073fcfd','对 我放一楼门卫那了',JSON_ARRAY(JSON_OBJECT('type','text','text','对 我放一楼门卫那了')),@seed_time - INTERVAL 2 MINUTE),
  (X'01a2d609f395725dbc2d3cbba1b2d7f8',3,X'01a2d609f2e47796897b2a7e280a4d2b',X'01a2d609edd577429fc65b0d484354fd','好好好太感谢了',JSON_ARRAY(JSON_OBJECT('type','text','text','好好好太感谢了')),@seed_time - INTERVAL 1 MINUTE);

UPDATE conversations c SET last_sequence=(SELECT MAX(m.message_sequence) FROM messages m WHERE m.conversation_id=c.id),
  last_message_at=(SELECT MAX(m.created_at) FROM messages m WHERE m.conversation_id=c.id);
INSERT INTO conversation_participants(conversation_id,user_id,last_read_sequence,last_read_at)
SELECT m.conversation_id,s.user_id,m.message_sequence,m.created_at
FROM (SELECT X'01a2d609edcb772e9ce66bd8403ac105' AS user_id,X'01a2d609f35a7482b57f5a0397ec3d8d' AS message_id UNION ALL SELECT X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609f35b7159816bd7f4ae186f4a' UNION ALL SELECT X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609f2eb71c0a9ab425a016e069b' UNION ALL SELECT X'01a2d609edcd72a3bdfa8bde4bbb63fa',X'01a2d609f2ea77b7a9133e57f3b79f2d'
      UNION ALL SELECT X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609f2ed73ca85417672da00a889' UNION ALL SELECT X'01a2d609ede07077b1faed0636794008',X'01a2d609f2ee70cfa6ebe032199d3ff7' UNION ALL SELECT X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609f31e72d693d879a0672112e9' UNION ALL SELECT X'01a2d609eddc728083fdc9a8a55948b4',X'01a2d609f31f76c1b2b2199bd1a40fb0') s
JOIN messages m ON m.id=s.message_id;

INSERT INTO conversation_participants(conversation_id,user_id,last_read_sequence,last_read_at) VALUES
  (X'01a2d609f2be71e0b2e57ff7bef86b8e',X'01a2d609edcb772e9ce66bd8403ac105',2,@seed_time - INTERVAL 182 MINUTE),
  (X'01a2d609f2be71e0b2e57ff7bef86b8e',X'01a2d609edd37214b8d062bfb14b5198',3,@seed_time - INTERVAL 175 MINUTE),
  (X'01a2d609f2bf743784ac4b010cb49ccf',X'01a2d609edcc71aeb9ad416de5ad5f67',4,@seed_time - INTERVAL 2109 MINUTE),
  (X'01a2d609f2bf743784ac4b010cb49ccf',X'01a2d609edd775b38f1747b47a948533',4,@seed_time - INTERVAL 2109 MINUTE),
  (X'01a2d609f2c073c68949c1f837a038cf',X'01a2d609edeb70b1b5e5a682e61e16bd',6,@seed_time - INTERVAL 91 MINUTE),
  (X'01a2d609f2c073c68949c1f837a038cf',X'01a2d609eded710888559b5ce85556d8',7,@seed_time - INTERVAL 75 MINUTE),
  (X'01a2d609f2c1752b91460029148b46bb',X'01a2d609edec74b9bb90068f7afd5af8',4,@seed_time - INTERVAL 12 MINUTE),
  (X'01a2d609f2c1752b91460029148b46bb',X'01a2d609edee72fe9b4d9564a7f6437b',5,@seed_time - INTERVAL 8 MINUTE),
  (X'01a2d609f2c37026b4ae80a6c142df33',X'01a2d609edd37214b8d062bfb14b5198',4,@seed_time - INTERVAL 298 MINUTE),
  (X'01a2d609f2c37026b4ae80a6c142df33',X'01a2d609edd775b38f1747b47a948533',4,@seed_time - INTERVAL 298 MINUTE),
  (X'01a2d609f2c475139ceb02a436dc7688',X'01a2d609edcb772e9ce66bd8403ac105',2,@seed_time - INTERVAL 6 MINUTE),
  (X'01a2d609f2c475139ceb02a436dc7688',X'01a2d609edce714ba7ed95b0ef8a8f91',3,@seed_time - INTERVAL 4 MINUTE),
  (X'01a2d609f2c5732eaa82f5681479dad5',X'01a2d609edcb772e9ce66bd8403ac105',5,@seed_time - INTERVAL 290 MINUTE),
  (X'01a2d609f2c5732eaa82f5681479dad5',X'01a2d609edd47098aad9111a56a9dbcf',6,@seed_time - INTERVAL 280 MINUTE),
  (X'01a2d609f2c670bf85e42c3dd4675e93',X'01a2d609edcb772e9ce66bd8403ac105',3,@seed_time - INTERVAL 500 MINUTE),
  (X'01a2d609f2c670bf85e42c3dd4675e93',X'01a2d609edd673e8a202672e6bb973e3',3,@seed_time - INTERVAL 500 MINUTE),
  (X'01a2d609f2c774bb9f2efad67ce5cacf',X'01a2d609edcf755993a4f174eb820003',2,@seed_time - INTERVAL 375 MINUTE),
  (X'01a2d609f2c774bb9f2efad67ce5cacf',X'01a2d609edd9772b90eadd8dfd74d9fb',2,@seed_time - INTERVAL 375 MINUTE),
  (X'01a2d609f2c871aa86614088f694293d',X'01a2d609edcb772e9ce66bd8403ac105',2,@seed_time - INTERVAL 42 MINUTE),
  (X'01a2d609f2c871aa86614088f694293d',X'01a2d609ede4737e980baaafac09c916',3,@seed_time - INTERVAL 35 MINUTE),
  (X'01a2d609f2c973f38f87c862a5ca99cb',X'01a2d609edcb772e9ce66bd8403ac105',5,@seed_time - INTERVAL 1575 MINUTE),
  (X'01a2d609f2c973f38f87c862a5ca99cb',X'01a2d609edfa73ecb882137118107238',5,@seed_time - INTERVAL 1575 MINUTE);

INSERT INTO conversation_participants(conversation_id,user_id,last_read_sequence,last_read_at) VALUES
  (X'01a2d609f2ca7323b2a0e726b7f61071',X'01a2d609edcd72a3bdfa8bde4bbb63fa',4,@seed_time - INTERVAL 32 MINUTE),
  (X'01a2d609f2ca7323b2a0e726b7f61071',X'01a2d609edf17634a70e0189c7d72b6c',5,@seed_time - INTERVAL 19 MINUTE),
  (X'01a2d609f2cb72b9a332e2c7b4ae402a',X'01a2d609edd07742bfba8857867d0ebc',2,@seed_time - INTERVAL 31 MINUTE),
  (X'01a2d609f2cb72b9a332e2c7b4ae402a',X'01a2d609edcd72a3bdfa8bde4bbb63fa',3,@seed_time - INTERVAL 20 MINUTE),
  (X'01a2d609f2cd72a8820c32a026565eb4',X'01a2d609edd37214b8d062bfb14b5198',4,@seed_time - INTERVAL 71 MINUTE),
  (X'01a2d609f2cd72a8820c32a026565eb4',X'01a2d609edcf755993a4f174eb820003',4,@seed_time - INTERVAL 71 MINUTE),
  (X'01a2d609f2ce71a7b7d0685456e6867e',X'01a2d609edeb70b1b5e5a682e61e16bd',5,@seed_time - INTERVAL 285 MINUTE),
  (X'01a2d609f2ce71a7b7d0685456e6867e',X'01a2d609edf376199ccccd14d4d10cb6',4,@seed_time - INTERVAL 371 MINUTE),
  (X'01a2d609f2cf77378d666d7868bed49f',X'01a2d609edec74b9bb90068f7afd5af8',2,@seed_time - INTERVAL 93 MINUTE),
  (X'01a2d609f2cf77378d666d7868bed49f',X'01a2d609edf275dfb36a93820924b262',2,@seed_time - INTERVAL 93 MINUTE),
  (X'01a2d609f2d070b0a6a410042fb1daf6',X'01a2d609edec74b9bb90068f7afd5af8',2,@seed_time - INTERVAL 77 MINUTE),
  (X'01a2d609f2d070b0a6a410042fb1daf6',X'01a2d609edf771faa10fda5c8cf474ff',3,@seed_time - INTERVAL 63 MINUTE),
  (X'01a2d609f2d1726d9f21c2c24f96f471',X'01a2d609edd37214b8d062bfb14b5198',3,@seed_time - INTERVAL 8075 MINUTE),
  (X'01a2d609f2d1726d9f21c2c24f96f471',X'01a2d609edd673e8a202672e6bb973e3',3,@seed_time - INTERVAL 8075 MINUTE),
  (X'01a2d609f2d27100a50f1e66464e71d9',X'01a2d609eddc728083fdc9a8a55948b4',3,@seed_time - INTERVAL 517 MINUTE),
  (X'01a2d609f2d27100a50f1e66464e71d9',X'01a2d609ede172f2b802a75a384c9b3d',3,@seed_time - INTERVAL 517 MINUTE),
  (X'01a2d609f2d373e1ac65e7b08ee6bf50',X'01a2d609edd47098aad9111a56a9dbcf',4,@seed_time - INTERVAL 189 MINUTE),
  (X'01a2d609f2d373e1ac65e7b08ee6bf50',X'01a2d609edd876888ebb8fe101ee7786',4,@seed_time - INTERVAL 189 MINUTE),
  (X'01a2d609f2d477dbbb5fe7aa68af91cb',X'01a2d609edcb772e9ce66bd8403ac105',4,@seed_time - INTERVAL 2673 MINUTE),
  (X'01a2d609f2d477dbbb5fe7aa68af91cb',X'01a2d609eddc728083fdc9a8a55948b4',5,@seed_time - INTERVAL 2634 MINUTE),
  (X'01a2d609f2d67799a924abba105a2750',X'01a2d609edce714ba7ed95b0ef8a8f91',3,@seed_time - INTERVAL 6207 MINUTE),
  (X'01a2d609f2d67799a924abba105a2750',X'01a2d609ede7775a809cbb9ad71a9956',3,@seed_time - INTERVAL 6207 MINUTE),
  (X'01a2d609f2d7762b86d64b22d0ebf954',X'01a2d609edcf755993a4f174eb820003',3,@seed_time - INTERVAL 1968 MINUTE),
  (X'01a2d609f2d7762b86d64b22d0ebf954',X'01a2d609edf875259dce5b1329ccd116',3,@seed_time - INTERVAL 1968 MINUTE),
  (X'01a2d609f2d876078643f395b635469a',X'01a2d609edd27035bd0f9cedfe8713da',3,@seed_time - INTERVAL 1079 MINUTE),
  (X'01a2d609f2d876078643f395b635469a',X'01a2d609edf670b0a1d3d88cfbae1303',3,@seed_time - INTERVAL 1079 MINUTE);

INSERT INTO conversation_participants(conversation_id,user_id,last_read_sequence,last_read_at) VALUES
  (X'01a2d609f2d971c4a35baf52ae00b958',X'01a2d609edd775b38f1747b47a948533',3,@seed_time - INTERVAL 2 MINUTE),
  (X'01a2d609f2d971c4a35baf52ae00b958',X'01a2d609edec74b9bb90068f7afd5af8',4,@seed_time - INTERVAL 1 MINUTE),
  (X'01a2d609f2da7654826d184f7c025abc',X'01a2d609edce714ba7ed95b0ef8a8f91',4,@seed_time - INTERVAL 6 MINUTE),
  (X'01a2d609f2da7654826d184f7c025abc',X'01a2d609edde715a9a8ade6de8934529',4,@seed_time - INTERVAL 6 MINUTE),
  (X'01a2d609f2db7439ad41ced24364ca29',X'01a2d609edcc71aeb9ad416de5ad5f67',3,@seed_time - INTERVAL 5 MINUTE),
  (X'01a2d609f2db7439ad41ced24364ca29',X'01a2d609edd9772b90eadd8dfd74d9fb',4,@seed_time - INTERVAL 3 MINUTE),
  (X'01a2d609f2dc7708bdb399b6a72eb89e',X'01a2d609edd27035bd0f9cedfe8713da',4,@seed_time - INTERVAL 37 MINUTE),
  (X'01a2d609f2dc7708bdb399b6a72eb89e',X'01a2d609eded710888559b5ce85556d8',4,@seed_time - INTERVAL 37 MINUTE),
  (X'01a2d609f2dd765e938e5c0efdbc9097',X'01a2d609edcf755993a4f174eb820003',3,@seed_time - INTERVAL 11 MINUTE),
  (X'01a2d609f2dd765e938e5c0efdbc9097',X'01a2d609ede172f2b802a75a384c9b3d',4,@seed_time - INTERVAL 7 MINUTE),
  (X'01a2d609f2df725a8f70a4e728e96dff',X'01a2d609edd9772b90eadd8dfd74d9fb',4,@seed_time - INTERVAL 78 MINUTE),
  (X'01a2d609f2df725a8f70a4e728e96dff',X'01a2d609edf275dfb36a93820924b262',4,@seed_time - INTERVAL 78 MINUTE),
  (X'01a2d609f2e070cdb4e5a7adc7fa6c3e',X'01a2d609edd07742bfba8857867d0ebc',4,@seed_time - INTERVAL 30 MINUTE),
  (X'01a2d609f2e070cdb4e5a7adc7fa6c3e',X'01a2d609edf5740b8c1f54501073fcfd',3,@seed_time - INTERVAL 53 MINUTE),
  (X'01a2d609f2e17560a38ec43d240f81d3',X'01a2d609eddc728083fdc9a8a55948b4',4,@seed_time - INTERVAL 8 MINUTE),
  (X'01a2d609f2e17560a38ec43d240f81d3',X'01a2d609edee72fe9b4d9564a7f6437b',4,@seed_time - INTERVAL 8 MINUTE);

INSERT INTO conversation_participants(conversation_id,user_id,last_read_sequence,last_read_at) VALUES
  (X'01a2d609f2e273e99ed9ea57dd885e3b',X'01a2d609edd775b38f1747b47a948533',4,@seed_time - INTERVAL 2 MINUTE),
  (X'01a2d609f2e273e99ed9ea57dd885e3b',X'01a2d609ede172f2b802a75a384c9b3d',3,@seed_time - INTERVAL 4 MINUTE),
  (X'01a2d609f2e370ac9378bfb87afeb80f',X'01a2d609eddc728083fdc9a8a55948b4',4,@seed_time - INTERVAL 7 MINUTE),
  (X'01a2d609f2e370ac9378bfb87afeb80f',X'01a2d609edeb70b1b5e5a682e61e16bd',4,@seed_time - INTERVAL 7 MINUTE),
  (X'01a2d609f2e47796897b2a7e280a4d2b',X'01a2d609edd577429fc65b0d484354fd',3,@seed_time - INTERVAL 1 MINUTE),
  (X'01a2d609f2e47796897b2a7e280a4d2b',X'01a2d609edf5740b8c1f54501073fcfd',2,@seed_time - INTERVAL 2 MINUTE);

INSERT INTO user_blocks(id,blocker_id,blocked_id) VALUES(X'01a2d609f396721cae1f5f74095a704a',X'01a2d609ede9701b9b59c44370d19158',X'01a2d609edea75ea99bd3cbe86dec8e0'),(X'01a2d609f39775d5bbe1c495e407d5cd',X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edfa73ecb882137118107238');

UPDATE files f JOIN completion_proof_files pf ON pf.file_id=f.id JOIN completion_proofs p ON p.id=pf.proof_id
SET f.created_at=p.submitted_at;
UPDATE files f JOIN task_dispute_files df ON df.file_id=f.id SET f.created_at=df.created_at;
UPDATE files f JOIN messages m ON BIN_TO_UUID(f.id) MEMBER OF (JSON_EXTRACT(m.content, '$[*].fileId')) SET f.created_at=m.created_at;

INSERT INTO moderation_decisions(id,target_type,target_id,handler_id,action,decision_note,target_user_id,handled_at)
VALUES(X'01a2d609f2b87491b62baed156a78d95','POST',X'01a2d609eedf74c4bfaed947a90a764d',X'01a2d609edca720f87b0a7b59f575e94','DISMISSED','作者在楼内说明了画图时的朝向，已置顶插座开关的位置。',X'01a2d609edcb772e9ce66bd8403ac105',@seed_time);
INSERT INTO reports(id,reporter_id,target_type,target_id,target_owner_id,reason,description,evidence_snapshot,
                    evidence_file_ids,status,moderation_decision_id,created_at,handled_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), X'01a2d609edce714ba7ed95b0ef8a8f91','POST',p.id,p.author_id,'插座图画反了','从电梯出来靠窗那排应该在右边，担心会带错路。',
       JSON_OBJECT('title',p.title,'content',p.content,'tags',
                   (SELECT JSON_ARRAYAGG(tag) FROM post_tags WHERE post_id=p.id),'status',IF(p.comments_closed, 'CLOSED', p.status)),
       JSON_ARRAY(BIN_TO_UUID(X'01a2d609ee1d7699a99f7271e9d850b5')),'DISMISSED',X'01a2d609f2b87491b62baed156a78d95',@seed_time - INTERVAL 1 HOUR,@seed_time
FROM posts p WHERE p.id=X'01a2d609eedf74c4bfaed947a90a764d';
INSERT INTO reports(id,reporter_id,target_type,target_id,target_owner_id,reason,description,evidence_snapshot,
                    evidence_file_ids,status,moderation_decision_id,created_at,handled_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), X'01a2d609edcb772e9ce66bd8403ac105','MESSAGE',m.id,m.sender_id,'反复推销','我明确拒绝了团购邀请，对方还在发广告。',
       JSON_OBJECT('conversationId',BIN_TO_UUID(m.conversation_id),'targetMessageId',BIN_TO_UUID(m.id),'targetContent',m.preview,'messages',
                   (SELECT JSON_ARRAYAGG(JSON_OBJECT('id',BIN_TO_UUID(id),'senderId',BIN_TO_UUID(sender_id),'parts',content,'createdAt',DATE_FORMAT(created_at,'%Y-%m-%dT%H:%i:%s')))
                    FROM messages WHERE conversation_id=m.conversation_id)),
       JSON_ARRAY(),'PENDING',NULL,@seed_time,NULL
FROM messages m JOIN conversations c ON c.id=m.conversation_id AND c.last_sequence=m.message_sequence WHERE c.id=X'01a2d609f2c973f38f87c862a5ca99cb';

INSERT INTO moderation_decisions(id,target_type,target_id,handler_id,action,severity,decision_note,target_user_id,handled_at)
VALUES(X'01a2d609f2b97673be210378c6e43d1e','POST',X'01a2d609ef7170508559faba1f2b3bb2',X'01a2d609edca720f87b0a7b59f575e94','PUNISHED','MODERATE','该帖面向多个社团反复招揽印刷订单，已隐藏。',X'01a2d609edfa73ecb882137118107238',@seed_time - INTERVAL 78 HOUR);

INSERT INTO reports(id,reporter_id,target_type,target_id,target_owner_id,reason,description,evidence_snapshot,
                    evidence_file_ids,status,moderation_decision_id,created_at,handled_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), r.reporter,'POST',p.id,p.author_id,r.reason,r.detail,JSON_OBJECT('title',p.title,'content',p.content,'tags',
       (SELECT JSON_ARRAYAGG(tag) FROM post_tags WHERE post_id=p.id),'status','PUBLISHED'),JSON_ARRAY(),
       IF(p.id=X'01a2d609ef7170508559faba1f2b3bb2','PUNISHED','PENDING'),IF(p.id=X'01a2d609ef7170508559faba1f2b3bb2',X'01a2d609f2b97673be210378c6e43d1e',NULL),@seed_time - INTERVAL r.age HOUR,IF(p.id=X'01a2d609ef7170508559faba1f2b3bb2',@seed_time - INTERVAL 78 HOUR,NULL)
FROM posts p JOIN (
    SELECT X'01a2d609ef7170508559faba1f2b3bb2' post_id,X'01a2d609edd673e8a202672e6bb973e3' reporter,'重复广告' reason,'刚在换书摊收到了相同的推销私信。' detail,82 age
    UNION ALL SELECT X'01a2d609ef6e71439d9e1ce1f28b8f95',X'01a2d609edeb70b1b5e5a682e61e16bd','疑似商家引流','之前是卖挂绳，这次又在拉人印社刊。',17
    UNION ALL SELECT X'01a2d609ef6e71439d9e1ce1f28b8f95',X'01a2d609eded710888559b5ce85556d8','报价不透明','问了几次都让先报印量，担心还要额外收钱。',11
) r ON p.id=r.post_id;

INSERT INTO reports(id,reporter_id,target_type,target_id,target_owner_id,reason,description,evidence_snapshot,evidence_file_ids,created_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), X'01a2d609edf376199ccccd14d4d10cb6','REPLY',r.id,r.author_id,'疑似推销','和之前团购帖的报价话术很像，请一起看看。',
       JSON_OBJECT('content',r.content,'postId',BIN_TO_UUID(p.id),'postTitle',p.title),JSON_ARRAY(),@seed_time - INTERVAL 9 HOUR
FROM replies r JOIN posts p ON p.id=r.post_id WHERE r.id=X'01a2d609f03576e9a37010292532596d'
UNION ALL
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), X'01a2d609ede2775fb28c6330238e32be','TASK',t.id,t.requester_id,'疑似代做','想确认是不是要直接帮忙完成课程作业。',
       JSON_OBJECT('taskId',BIN_TO_UUID(t.id),'status',t.status,'title',t.title,'description',t.description,'campus',t.campus,
                   'location',t.location,'deliveryLocation',t.delivery_location,'completionStandard',t.completion_standard,
                   'rewardDescription',t.reward_description),JSON_ARRAY(),@seed_time - INTERVAL 3 MINUTE
FROM tasks t WHERE id=X'01a2d609f1b073af9bdd3acc82af429b'
UNION ALL
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), X'01a2d609edcb772e9ce66bd8403ac105','USER',p.user_id,p.user_id,'反复推销','拒绝团购之后还在给我发报价，希望核对一下这个账号。',
       JSON_OBJECT('nickname',p.nickname,'bio',p.bio,'campus',p.campus,'college',p.college,
                   'interestTags',p.interest_tags,'skillTags',p.skill_tags),JSON_ARRAY(),@seed_time - INTERVAL 25 HOUR
FROM user_profiles p WHERE user_id=X'01a2d609edfa73ecb882137118107238';

INSERT INTO payment_orders(id,order_no,biz_type,biz_id,payer_id,payee_id,amount,status,created_at,settled_at,refunded_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant),CONCAT('DEMO-ESCROW-',HEX(RIGHT(id,8))),'TASK_ESCROW',id,requester_id,IF(status='COMPLETED',provider_id,NULL),reward_amount,
       CASE WHEN status='COMPLETED' THEN 'SETTLED' WHEN status IN ('CANCELLED','REJECTED') THEN 'REFUNDED'
            ELSE 'FROZEN' END, created_at, completed_at,
       IF(status IN ('CANCELLED','REJECTED'),COALESCE(cancelled_at,updated_at),NULL)
FROM tasks WHERE reward_type='ONLINE';

DROP TEMPORARY TABLE IF EXISTS seed_ledger;
CREATE TEMPORARY TABLE seed_ledger (
  seq INT AUTO_INCREMENT PRIMARY KEY, user_id BINARY(16), order_id BINARY(16), type VARCHAR(30), delta INT,
  frozen INT, occurred_at DATETIME, biz_type VARCHAR(50), biz_id BINARY(16), remark VARCHAR(100)
);
INSERT INTO seed_ledger(user_id,type,delta,frozen,occurred_at,biz_type,biz_id,remark)
SELECT user_id,'INITIAL_VERIFICATION',100,0,reviewed_at,'VERIFICATION',id,'首次实名认证' FROM campus_verifications WHERE status='VERIFIED';
INSERT INTO point_check_ins(user_id,check_in_date,reward_amount,created_at)
SELECT u.id,DATE(@seed_time - INTERVAL d.days_ago DAY),5,
       IF(d.days_ago=0,DATE(@seed_time)+INTERVAL (TIME_TO_SEC(TIME(@seed_time))*MOD(CRC32(u.id)*17,97) DIV 100) SECOND,
          DATE(@seed_time - INTERVAL d.days_ago DAY) + INTERVAL (440+MOD(CRC32(u.id)*37+d.days_ago*83,736)) MINUTE)
FROM users u CROSS JOIN (SELECT 0 AS days_ago UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3
                         UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6) d
WHERE u.id IN (X'01a2d609edcb772e9ce66bd8403ac105',X'01a2d609edcc71aeb9ad416de5ad5f67',X'01a2d609edce714ba7ed95b0ef8a8f91',X'01a2d609edd37214b8d062bfb14b5198',X'01a2d609edd673e8a202672e6bb973e3',X'01a2d609eddc728083fdc9a8a55948b4',X'01a2d609ede2775fb28c6330238e32be',X'01a2d609ede7775a809cbb9ad71a9956',X'01a2d609edeb70b1b5e5a682e61e16bd',X'01a2d609edec74b9bb90068f7afd5af8',X'01a2d609eded710888559b5ce85556d8',X'01a2d609edee72fe9b4d9564a7f6437b',X'01a2d609edf275dfb36a93820924b262',X'01a2d609edf771faa10fda5c8cf474ff') AND (u.id=X'01a2d609edec74b9bb90068f7afd5af8' OR MOD(CRC32(u.id)+d.days_ago,3)<>0)
  AND (d.days_ago>0 OR u.id IN (X'01a2d609eddc728083fdc9a8a55948b4',X'01a2d609edec74b9bb90068f7afd5af8',X'01a2d609edf275dfb36a93820924b262'));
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
INSERT INTO point_transactions(id,user_id,payment_order_id,type,balance_delta,frozen_delta,balance_after,frozen_after,
                               biz_type,biz_id,remark,created_at)
SELECT CONCAT(UNHEX(LPAD(HEX(@seed_ms + ROW_NUMBER() OVER (ORDER BY occurred_at,seq)),12,'0')), (RANDOM_BYTES(10) & @random_mask) | @version_variant), user_id,order_id,type,delta,frozen,SUM(delta) OVER w,SUM(frozen) OVER w,biz_type,biz_id,remark,occurred_at
FROM seed_ledger WINDOW w AS (PARTITION BY user_id ORDER BY occurred_at,seq) ORDER BY occurred_at,seq;
INSERT INTO point_accounts(id,user_id,balance,frozen_balance)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), u.id,COALESCE(SUM(t.balance_delta),0),COALESCE(SUM(t.frozen_delta),0)
FROM users u LEFT JOIN point_transactions t ON t.user_id=u.id GROUP BY u.id;

INSERT INTO notifications(id,receiver_id,type,title,content,related_type,related_id,actor_id,reply_id,read_at,created_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), IFNULL(parent.author_id,p.author_id),'POST_REPLY',IF(parent.id IS NULL,'帖子收到新回复','你的回复收到新回复'),
       CONCAT('帖子“',p.title,'”：',r.content),'POST',p.id,r.author_id,r.id,
       IF(r.created_at < @seed_time - INTERVAL 24 HOUR,r.created_at + INTERVAL 1 HOUR,NULL),r.created_at
FROM replies r JOIN posts p ON p.id=r.post_id LEFT JOIN replies parent ON parent.id=r.parent_reply_id
WHERE r.author_id <> IFNULL(parent.author_id,p.author_id);
INSERT INTO notifications(id,receiver_id,type,title,content,related_type,related_id,actor_id,reply_id,created_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), r.author_id,'REPLY_PINNED','回复已被置顶',p.title,'POST',p.id,p.author_id,r.id,r.created_at + INTERVAL 2 MINUTE
FROM posts p JOIN replies r ON r.id=p.pinned_reply_id WHERE r.author_id<>p.author_id;
INSERT INTO notifications(id,receiver_id,type,title,content,related_type,related_id,actor_id,application_id,created_at,read_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), t.requester_id,'APPLICATION_CREATED','收到新的任务申请',t.title,'TASK',t.id,
       a.applicant_id,a.id,a.created_at,a.handled_at
FROM task_applications a JOIN tasks t ON t.id=a.task_id;

INSERT INTO notifications(id,receiver_id,type,title,content,related_type,related_id,actor_id,created_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), requester_id,'DIRECT_ACCEPTED','任务已确定接单者',title,'TASK',id,provider_id,accepted_at
FROM tasks WHERE matching_mode='DIRECT_ACCEPT' AND provider_id IS NOT NULL;
INSERT INTO notifications(id,receiver_id,type,title,content,related_type,related_id,actor_id,created_at,read_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), followee_id,'USER_FOLLOWED','新增关注','有同学关注了你。','USER',follower_id,follower_id,created_at,IF(created_at<@seed_time - INTERVAL 1 DAY,created_at+INTERVAL 1 HOUR,NULL)
FROM user_follows;
UPDATE notifications SET read_at=created_at + INTERVAL 30 MINUTE
WHERE read_at IS NULL AND type IN ('DIRECT_ACCEPTED','APPLICATION_CREATED') AND created_at<@seed_time - INTERVAL 24 HOUR;

INSERT INTO notifications(id,receiver_id,type,title,content,related_type,related_id,actor_id,proof_id,created_at,read_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), t.requester_id,'PROOF_SUBMITTED','对方已提交完成说明，请验收',t.title,'TASK',t.id,t.provider_id,p.id,p.submitted_at,
       COALESCE(p.rejected_at,t.completed_at)
FROM completion_proofs p JOIN tasks t ON t.id=p.task_id
UNION ALL
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), t.provider_id,'COMPLETION_REJECTED','请修改后重新提交',p.reject_reason,'TASK',t.id,t.requester_id,p.id,p.rejected_at,
       IF(t.status='PENDING_CONFIRMATION',p.rejected_at+INTERVAL 1 HOUR,NULL)
FROM completion_proofs p JOIN tasks t ON t.id=p.task_id WHERE p.rejected_at IS NOT NULL
UNION ALL
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), t.provider_id,'COMPLETION_CONFIRMED','任务已完成',t.title,'TASK',t.id,t.requester_id,p.id,t.completed_at,
       t.completed_at+INTERVAL 1 HOUR
FROM completion_proofs p JOIN tasks t ON t.id=p.task_id
WHERE t.status='COMPLETED' AND p.rejected_at IS NULL;

INSERT INTO notifications(id,receiver_id,type,title,content,related_type,related_id,actor_id,negotiation_id,created_at,read_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), IF(n.initiator_id=t.requester_id,t.provider_id,t.requester_id),'NEGOTIATION_REQUESTED','对方申请取消任务',
       t.title,'TASK',t.id,n.initiator_id,n.id,n.created_at,n.handled_at
FROM task_negotiations n JOIN tasks t ON t.id=n.task_id
UNION ALL
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), IF(n.handler_id=t.requester_id,t.provider_id,t.requester_id),CONCAT('NEGOTIATION_',n.status),
       CASE n.status WHEN 'ACCEPTED' THEN '对方同意了你的申请，任务已取消'
          WHEN 'REJECTED' THEN '对方拒绝了你的取消申请' ELSE '对方撤回了取消申请' END,
       t.title,'TASK',t.id,n.handler_id,n.id,n.handled_at,n.handled_at+INTERVAL 20 MINUTE
FROM task_negotiations n JOIN tasks t ON t.id=n.task_id WHERE n.status IN ('ACCEPTED','REJECTED','WITHDRAWN');

INSERT INTO notifications(id,receiver_id,type,title,content,related_type,related_id,actor_id,created_at,read_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), reviewee_id,'REVIEW_RECEIVED','收到合作评价',CONCAT('对方给出了 ',rating,' 星评价'),
       'TASK',task_id,reviewer_id,created_at,created_at+INTERVAL 1 HOUR FROM reviews
UNION ALL
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), t.provider_id,'DELIVERY_EXTENDED','交付期限已延长',t.title,'TASK',t.id,
       t.requester_id,h.created_at,NULL FROM tasks t JOIN task_histories h ON h.task_id=t.id WHERE h.event_type='EXTENDED'
UNION ALL
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), requester_id,'OPEN_TIMEOUT_CANCELLED','招募到期，任务已取消',title,'TASK',id,NULL,cancelled_at,
       cancelled_at+INTERVAL 2 HOUR FROM tasks WHERE cancellation_reason='RECRUITMENT_TIMEOUT';

INSERT INTO notifications(id,receiver_id,type,title,content,related_type,related_id,actor_id,application_id,created_at,read_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), a.applicant_id,CONCAT('APPLICATION_',a.status),
       CASE a.status WHEN 'ACCEPTED' THEN '发布人已选定接单人' WHEN 'REJECTED' THEN '本次申请未被选中'
            ELSE '任务招募已变更，申请已取消' END,t.title,'TASK',t.id,IF(a.status='CANCELLED',NULL,t.requester_id),
       a.id,a.handled_at,a.handled_at+INTERVAL 15 MINUTE
FROM task_applications a JOIN tasks t ON t.id=a.task_id WHERE a.status IN ('ACCEPTED','REJECTED','CANCELLED');

INSERT INTO notifications(id,receiver_id,type,title,content,related_type,related_id,actor_id,created_at,read_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), IF(d.initiator_id=t.requester_id,t.provider_id,t.requester_id),'DISPUTE_OPENED','对方申请了平台介入',
       t.title,'DISPUTE',d.id,d.initiator_id,d.created_at,d.handled_at
FROM task_disputes d JOIN tasks t ON t.id=d.task_id
UNION ALL
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), u.id,'DISPUTE_RESOLVED','平台已处理，任务已取消，报酬已退回发布人',t.title,'DISPUTE',d.id,NULL,
       d.handled_at,d.handled_at+INTERVAL 1 HOUR
FROM task_disputes d JOIN tasks t ON t.id=d.task_id JOIN users u ON u.id IN (t.provider_id,t.requester_id)
WHERE d.status='RESOLVED' AND t.status='CANCELLED' AND t.reward_type='ONLINE';

INSERT INTO notifications(id,receiver_id,type,title,content,related_type,related_id,created_at,read_at)
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), user_id,'VERIFICATION_REVIEWED','实名审核结果',COALESCE(reject_reason,'认证已通过'),'VERIFICATION',id,
       reviewed_at,IF(status='REJECTED',NULL,reviewed_at+INTERVAL 1 HOUR)
FROM campus_verifications WHERE reviewed_at IS NOT NULL AND user_id<>reviewer_id
UNION ALL
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), author_id,'CONTENT_REVIEWED','内容审核结果',IF(status='APPROVED','内容已通过审核',decision_note),
       target_type,target_id,handled_at,handled_at+INTERVAL 1 HOUR
FROM content_review_tickets WHERE status IN ('APPROVED','REJECTED')
UNION ALL
SELECT CONCAT(@uuid_time, (RANDOM_BYTES(10) & @random_mask) | @version_variant), u.id,'REPORT_RESOLVED','举报处置结果',d.decision_note,'REPORT',r.id,d.handled_at,NULL
FROM reports r JOIN moderation_decisions d ON d.id=r.moderation_decision_id
JOIN users u ON u.id=r.reporter_id OR (d.action='PUNISHED' AND u.id=r.target_owner_id);

COMMIT;
