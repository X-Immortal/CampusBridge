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

INSERT INTO user_profiles(user_id,nickname,campus,college,bio,interest_tags,skill_tags) VALUES
  (1, '平台管理员', '仙林', '软件学院', '轮值处理校园认证、帖子审核和履约争议。材料不齐时会把需要核对的房间号、时间或交接记录写进处理意见。', JSON_ARRAY('治理', '审核'), JSON_ARRAY('协调', '值班')),
  (2, '陈月', '仙林', '软件学院', '平时在图书馆三层写作业，周末给读书会做展签、摆旧书摊。找我交接书的话，午饭后西连廊最方便。', JSON_ARRAY('跑腿', '摄影'), JSON_ARRAY('前端', '文档')),
  (3, '梁帆', '仙林', '计算机学院', '电子社的工具箱暂时归我管。喜欢给旧电脑续命，骑车经过图书馆时也会帮忙捎一袋书。', JSON_ARRAY('技术', '二手'), JSON_ARRAY('Linux', '算法')),
  (4, '孙琪', '鼓楼', '商学院', '办事认真，擅长流程类代办。', JSON_ARRAY('代办', '表格'), JSON_ARRAY('Excel', '沟通')),
  (5, '周婷', '仙林', '新闻传播学院', '会写活动推文，也会帮忙拍照。', JSON_ARRAY('活动', '写作'), JSON_ARRAY('摄影', '宣传')),
  (6, '王昊', '仙林', '物理学院', '实验室和快递站两头跑。', JSON_ARRAY('快递', '实验'), JSON_ARRAY('搬运', '整理')),
  (7, '陆嘉', '鼓楼', '医学院', '经常帮同学带药和代交材料。', JSON_ARRAY('医疗', '跑腿'), JSON_ARRAY('耐心', '执行')),
  (8, '何霖', '仙林', '外国语学院', '想找语言搭子，也会答疑。', JSON_ARRAY('英语', '法语'), JSON_ARRAY('口语', '翻译')),
  (9, '高远', '仙林', '地理与海洋科学学院', '喜欢骑车，顺路任务接得多。', JSON_ARRAY('骑行', '地图'), JSON_ARRAY('跑腿', '导航')),
  (10, '彭欣', '仙林', '文学院', '二手书和课程资料整理达人。', JSON_ARRAY('二手书', '课程'), JSON_ARRAY('整理', '答疑')),
  (11, '唐逸', '鼓楼', '法学院', '擅长流程提醒和规则说明。', JSON_ARRAY('办事', '咨询'), JSON_ARRAY('法条检索', '沟通')),
  (12, '徐云', '仙林', '环境学院', '社团事务多，经常发组队帖。', JSON_ARRAY('社团', '公益'), JSON_ARRAY('组织', '提醒')),
  (13, '邵安', '仙林', '工程管理学院', '擅长借工具和修小东西。', JSON_ARRAY('工具', '维修'), JSON_ARRAY('焊接', '安装')),
  (14, '乔楠', '鼓楼', '历史学院', '爱逛二手群，也爱参加讲座。', JSON_ARRAY('讲座', '二手'), JSON_ARRAY('沟通', '记录')),
  (15, '杜哲', '仙林', '数学学院', '经常帮低年级同学看作业。', JSON_ARRAY('数学', '答疑'), JSON_ARRAY('高数', '线代')),
  (16, '傅莹', '仙林', '化学化工学院', '实验课多，常求顺路带物。', JSON_ARRAY('实验', '代拿'), JSON_ARRAY('细致', '协作')),
  (17, '任可', '仙林', '人工智能学院', '乐于接配环境和脚本小单。', JSON_ARRAY('脚本', 'Linux'), JSON_ARRAY('Python', '部署')),
  (18, '毛茂', '鼓楼', '社会学院', '社调问卷和访谈互助积极。', JSON_ARRAY('问卷', '访谈'), JSON_ARRAY('采访', '整理')),
  (19, '叶欣', '仙林', '生命科学学院', '作息早，适合接早场任务。', JSON_ARRAY('早起', '实验'), JSON_ARRAY('守时', '细心')),
  (20, '林墨', '仙林', '哲学系', '会逛展，也会一起去讲座。', JSON_ARRAY('讲座', '阅读'), JSON_ARRAY('记录', '交流')),
  (21, '宋然', '鼓楼', '建筑与城市规划学院', '图纸打印和模型材料经验多。', JSON_ARRAY('打印', '模型'), JSON_ARRAY('排版', '采购')),
  (22, '江楠', '仙林', '电子科学与工程学院', '帮忙借板子、买元件很熟。', JSON_ARRAY('硬件', '元件'), JSON_ARRAY('焊接', '调试')),
  (23, '陶乐', '仙林', '教育研究院', '爱组织自习搭子和复习群。', JSON_ARRAY('自习', '复习'), JSON_ARRAY('组织', '提醒')),
  (24, '顾雯', '鼓楼', '国际关系学院', '常帮交换生处理校园事务。', JSON_ARRAY('国际生', '咨询'), JSON_ARRAY('英文邮件', '沟通')),
  (25, '陆宸', '仙林', '天文与空间科学学院', '夜猫子，适合晚间紧急任务。', JSON_ARRAY('夜跑', '急单'), JSON_ARRAY('守时', '搬运')),
  (26, '谢雨', '仙林', '管理学院', '做事稳，喜欢接资料整理任务。', JSON_ARRAY('资料', '代办'), JSON_ARRAY('表格', '归档')),
  (27, '依然', '仙林', '软件学院', '刚注册，资料已提交审核。', JSON_ARRAY('新生', '问路'), JSON_ARRAY('沟通', '记录')),
  (28, '蔡溪', '鼓楼', '商学院', '准备开始接一些小任务。', JSON_ARRAY('表格', '学习'), JSON_ARRAY('整理', '执行')),
  (29, '齐木', '仙林', '信息管理学院', '刚来平台，先看看帖子。', JSON_ARRAY('二手', '咨询'), JSON_ARRAY('检索', '写作')),
  (30, '安然', '鼓楼', '文学院', '平时潜水，偶尔回帖。', JSON_ARRAY('讲座', '书单'), JSON_ARRAY('校对', '记录'));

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

UPDATE posts SET pinned_reply_id=1 WHERE id=1;

INSERT INTO post_interactions(user_id,target_type,target_id,type,created_at)
SELECT r.author_id,'POST',p.id,'LIKE',MIN(r.created_at)
FROM replies r JOIN posts p ON p.id=r.post_id WHERE r.author_id<>p.author_id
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
  (1, 2, 'ERRAND', 'DIRECT_ACCEPT', '从图书馆取回读书会的展签样稿', '上周借给展陈组校对的六张样稿已经装进牛皮纸袋。我临时要带新生参观，想请从图书馆往教学区走的同学顺带一程。纸面有铅笔批注，请平放，别对折。', '仙林', '图书馆一楼服务台', '逸夫楼连廊', @seed_time - INTERVAL 137 HOUR, @seed_time - INTERVAL 137 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 20, '对照袋口的六个编号，把纸袋交给读书会值班同学。', 1, '走东侧连廊避开楼梯口的人流，纸袋写着“展签二校”。', 3, @seed_time - INTERVAL 151 HOUR, @seed_time - INTERVAL 148 HOUR, NULL, NULL, NULL, 'COMPLETED', @seed_time - INTERVAL 155 HOUR, @seed_time - INTERVAL 155 HOUR),
  (2, 3, 'AGENCY', 'APPLICATION', '替电子社递交两间教室的借用回执', '社团准备分组试装套件，借用单上列了两间教室。纸质单我已签好，麻烦到值班窗口递交并核对两间是否都登记。窗口如果只批了一间，先留言告诉我具体是哪一间。', '仙林', '学生活动中心值班窗', NULL, @seed_time + INTERVAL 12 HOUR, @seed_time + INTERVAL 12 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 18, '回传有房间号的回执，说明两间教室各自的登记结果。', 0, NULL, 4, @seed_time - INTERVAL 70 HOUR, NULL, NULL, NULL, NULL, 'DISPUTED', @seed_time - INTERVAL 76 HOUR, @seed_time - INTERVAL 76 HOUR),
  (3, 12, 'AGENCY', 'APPLICATION', '旧书交换日想请人试走志愿者签到路线', '我把签到桌移到连廊后，新来的志愿者可能找不到。想请第一次来的人拿着指示卡走一遍，把第一次停下来找路的位置记下来，现场不用登记个人资料。', '仙林', '图书馆西连廊', NULL, @seed_time + INTERVAL 72 HOUR, @seed_time + INTERVAL 72 HOUR + INTERVAL 1 DAY, 'FREE', NULL, NULL, '从入口走到签到桌，反馈一处最难辨认的指示。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'PENDING_REVIEW', @seed_time - INTERVAL 22 HOUR, @seed_time - INTERVAL 22 HOUR),
  (4, 5, 'ERRAND', 'APPLICATION', '把话剧社的节目单送到小剧场侧门', '彩排时前台要按节目单试报幕。打印店已把四十份分成两包，请在彩排开始前交给拿蓝夹板的场务。如果场务没到，先在站内联系我，侧门没有代收架。', '仙林', '南门文印店', '黑匣子剧场侧门', @seed_time - INTERVAL 112 HOUR, @seed_time - INTERVAL 112 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 26, '场务点清两包，并在群内确认收到。', 0, '从操场一侧进，不要把节目单留在门外。', 6, @seed_time - INTERVAL 126 HOUR, NULL, @seed_time - INTERVAL 103 HOUR, 'BREACH_REFUND', NULL, 'CANCELLED', @seed_time - INTERVAL 130 HOUR, @seed_time - INTERVAL 130 HOUR),
  (6, 6, 'AGENCY', 'DIRECT_ACCEPT', '帮我看一眼北棚大件的取货时段', '快递站把几件大件临时挪到了北棚，通知里没写晚课后能不能取。顺路经过的同学帮忙看一下棚边公告，记下取货时段和需要带的材料即可。', '仙林', '北区快递站', NULL, @seed_time - INTERVAL 44 HOUR, @seed_time - INTERVAL 44 HOUR + INTERVAL 1 DAY, 'FREE', NULL, NULL, '告诉我公告上的时间，以及是否需要取件码以外的材料。', 0, NULL, NULL, NULL, NULL, @seed_time - INTERVAL 50 HOUR, 'REQUESTER_CANCELLED', NULL, 'CANCELLED', @seed_time - INTERVAL 62 HOUR, @seed_time - INTERVAL 50 HOUR),
  (7, 11, 'AGENCY', 'APPLICATION', '想请同学替缺席的人完成讲座签到', '我们组有两个人撞了实验课，报名后才发现讲座要现场核验。我想请到场的同学顺手给他们也记个到，之后我再把笔记发过去。', '鼓楼', '鼓楼报告厅入口', NULL, @seed_time - INTERVAL 80 HOUR, @seed_time - INTERVAL 80 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 12, '把缺席成员登记为到场。', 0, NULL, NULL, NULL, NULL, NULL, NULL, '讲座需本人现场登记，不能替缺席成员签到。', 'REJECTED', @seed_time - INTERVAL 98 HOUR, @seed_time - INTERVAL 95 HOUR),
  (8, 2, 'TUTORING', 'APPLICATION', '一起把读书会海报的三处小字调到能印出来', '手机预览时很清楚，印到 A5 之后两行活动地点挤成了一团。我会带排版源文件和上次印坏的样张，想找有实际印刷经验的同学面对面一起改，最后当场试印一份。

我想试两版：一版保留现在的两栏，另一版把时间和地点排成一行。第一次试印以后，我们站到公告板前读一遍，再决定哪版留。请在申请里说你用过哪种排版工具，我好提前把文件导成能打开的格式。', '仙林', '图书馆一楼讨论区', NULL, @seed_time + INTERVAL 11 DAY, @seed_time + INTERVAL 11 DAY + INTERVAL 1 DAY, 'ONLINE', NULL, 24, 'A5 黑白试样上能分清两场活动的地点，保留可编辑文件。', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'OPEN', @seed_time - INTERVAL 16 HOUR, @seed_time - INTERVAL 16 HOUR),
  (9, 3, 'TUTORING', 'DIRECT_ACCEPT', '陪我排查一次旧电脑合盖后外接屏不亮', '同一条线接室友的电脑是好的，我想从电源设置和显示输出开始一项项排除。手边有转接头和另一块屏幕，希望你带着我自己操作，把最后能复现的步骤记下来。

现在能稳定重现的是接电源、接显示器、合盖等五秒，再按外接键盘。拔掉转接头重插有时候能亮，但那样就丢了现场。希望先记录一次原样，再改一项试一项。资料都存在我自己的电脑上，现场我来输入密码。', '仙林', '计算机楼开放工位', NULL, @seed_time + INTERVAL 5 DAY, @seed_time + INTERVAL 5 DAY + INTERVAL 1 DAY, 'ONLINE', NULL, 15, '合盖和唤醒各试两轮，留下设置记录或仍可复现的最短步骤。', 0, NULL, 17, @seed_time - INTERVAL 4 HOUR, NULL, NULL, NULL, NULL, 'IN_PROGRESS', @seed_time - INTERVAL 46 HOUR, @seed_time - INTERVAL 46 HOUR),
  (10, 2, 'ERRAND', 'DIRECT_ACCEPT', '把预订好的三本旧书带到交换摊', '文学院资料室帮我留了三本散文集，摊位刚开没人能走开。书都贴好了绿色便签，带到后请交给摊上管登记本的同学，别混进自由交换那一箱。', '仙林', '文学院资料室', '图书馆西连廊', @seed_time + INTERVAL 60 HOUR, @seed_time + INTERVAL 60 HOUR + INTERVAL 1 DAY, 'ONLINE', NULL, 10, '登记本写下三个书名，摊主点收。', 0, '资料室只需报“交换摊”，不收款。', 3, @seed_time - INTERVAL 7 HOUR, NULL, NULL, NULL, NULL, 'PENDING_CONFIRMATION', @seed_time - INTERVAL 42 HOUR, @seed_time - INTERVAL 42 HOUR),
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

INSERT INTO task_drafts(id,requester_id,category,matching_mode,title,description,campus,location) VALUES
  (5,6,'AGENCY','APPLICATION','给物理楼的周转箱做借还标签','还差两种箱子的尺寸，等实验课结束量完再发。','仙林','物理楼大厅'),
  (6,2,'ERRAND','DIRECT_ACCEPT','闭摊后把读书会剩下的书送回资料室','箱数要等读书会结束才知道。书袋要分开，馆藏和可继续交换的各装一袋。','仙林','图书馆西连廊');

INSERT INTO task_applications(id,task_id,applicant_id,message,status,created_at,handled_at) VALUES
  (1,2,4,'我下午办场地报销也要去这个窗口，可以把两间房号分别记下。','ACCEPTED',@seed_time - INTERVAL 71 HOUR,@seed_time - INTERVAL 70 HOUR),
  (2,4,6,'有车筐能平放两包节目单，我下课后从南门过去。','ACCEPTED',@seed_time - INTERVAL 127 HOUR,@seed_time - INTERVAL 126 HOUR),
  (3,8,21,'建筑馆评图前经常要缩印。可以带两张纸试下最小字号和行距。','PENDING',@seed_time - INTERVAL 8 HOUR,NULL),
  (4,8,5,'我给戏剧社做过节目单，刚好有一张 A5 的旧样，可以放在一起比对。','PENDING',@seed_time - INTERVAL 3 HOUR,NULL),
  (5,8,10,'下午要看交换摊，没法赶上试印了，下次海报校对再叫我。','WITHDRAWN',@seed_time - INTERVAL 9 HOUR,@seed_time - INTERVAL 5 HOUR),
  (6,13,3,'有空去电子楼，能分清常用的视频接口和两种 USB 转接头。','PENDING',@seed_time - INTERVAL 3 HOUR,NULL);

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
UPDATE conversations c SET last_message_id=(SELECT MAX(m.id) FROM messages m WHERE m.conversation_id=c.id),
  last_message_at=(SELECT MAX(m.created_at) FROM messages m WHERE m.conversation_id=c.id);
INSERT INTO conversation_participants(conversation_id,user_id,last_read_message_id,last_read_at)
SELECT m.conversation_id,s.user_id,m.id,m.created_at
FROM (SELECT 2 AS user_id,3 AS message_id UNION ALL SELECT 3,12 UNION ALL SELECT 3,6 UNION ALL SELECT 4,5
      UNION ALL SELECT 2,8 UNION ALL SELECT 21,9 UNION ALL SELECT 3,11 UNION ALL SELECT 17,10) s
JOIN messages m ON m.id=s.message_id;

INSERT INTO user_blocks(blocker_id,blocked_id) VALUES(29,30);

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
VALUES(2,'MESSAGE',2,3,'请核对签收存根上的信息','我上传布展照片前想确认，这张交接存根是否包含不宜在社团群内转发的资料。',JSON_OBJECT('messages',JSON_ARRAY(
       JSON_OBJECT('id',1,'senderId',2,'content',(SELECT content FROM messages WHERE id=1)),
       JSON_OBJECT('id',2,'senderId',3,'content',(SELECT content FROM messages WHERE id=2)))),JSON_ARRAY(32),'PENDING',NULL,NULL);

INSERT INTO payment_orders(id,order_no,biz_type,biz_id,payer_id,payee_id,amount,status,created_at,settled_at,refunded_at)
SELECT id,CONCAT('DEMO-ESCROW-',id),'TASK_ESCROW',id,requester_id,IF(id=1,3,NULL),reward_amount,
       CASE WHEN id=1 THEN 'SETTLED' WHEN status IN ('CANCELLED','REJECTED') THEN 'REFUNDED'
            ELSE 'FROZEN' END, created_at, IF(id=1,@seed_time - INTERVAL 148 HOUR,NULL),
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
INSERT INTO notifications(receiver_id,type,title,content,related_type,related_id,actor_id,read_at,created_at)
SELECT provider_id,'COMPLETION_CONFIRMED','履约已完成',f.title,'TASK',f.id,f.requester_id,
       @seed_time - INTERVAL 147 HOUR,f.completed_at FROM tasks f WHERE f.id=1
UNION ALL
SELECT 3,'REVIEW_RECEIVED','收到履约评价','对方给出了 5 星评价','TASK',1,2,
       @seed_time - INTERVAL 143 HOUR,@seed_time - INTERVAL 145 HOUR
UNION ALL
SELECT t.requester_id,'APPLICATION_CREATED','收到新的任务申请',t.title,'TASK',a.task_id,a.applicant_id,
       IF(a.id=3,@seed_time - INTERVAL 7 HOUR,NULL),a.created_at
FROM task_applications a JOIN tasks t ON t.id=a.task_id WHERE a.id IN (3,4)
UNION ALL
SELECT f.requester_id,'DIRECT_ACCEPTED','任务已确定接单者',f.title,'TASK',f.id,f.provider_id,NULL,f.accepted_at
FROM tasks f WHERE f.id=9
UNION ALL
SELECT f.requester_id,'PROOF_SUBMITTED','完成凭证待确认',f.title,'TASK',f.id,f.provider_id,NULL,p.submitted_at
FROM tasks f JOIN completion_proofs p ON p.task_id=f.id WHERE f.id=10;
INSERT INTO notifications(receiver_id,type,title,content,related_type,related_id,actor_id,created_at)
SELECT followee_id,'USER_FOLLOWED','新增关注','有同学关注了你。','USER',follower_id,follower_id,created_at
FROM user_follows;
UPDATE notifications SET proof_id=1 WHERE type='COMPLETION_CONFIRMED';
UPDATE notifications SET proof_id=3 WHERE type='PROOF_SUBMITTED';
UPDATE notifications n JOIN task_applications a ON n.related_id=a.task_id AND n.actor_id=a.applicant_id
SET n.application_id=a.id WHERE n.type='APPLICATION_CREATED';
COMMIT;
