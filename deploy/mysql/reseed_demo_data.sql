USE campusbridge;
SET NAMES utf8mb4;
START TRANSACTION;

UPDATE tasks SET current_fulfillment_id=NULL WHERE current_fulfillment_id IS NOT NULL;
UPDATE conversations SET last_message_id=NULL WHERE last_message_id IS NOT NULL;
UPDATE posts SET accepted_reply_id=NULL WHERE accepted_reply_id IS NOT NULL;
DELETE FROM notifications;
DELETE FROM user_blocks;
DELETE FROM conversation_participants;
DELETE FROM messages;
DELETE FROM conversations;
DELETE FROM reports;
DELETE FROM moderation_decisions;
DELETE FROM content_review_tickets;
DELETE FROM reviews;
DELETE FROM fulfillment_histories;
DELETE FROM task_dispute_files;
DELETE FROM task_disputes;
DELETE FROM completion_proof_files;
DELETE FROM completion_proofs;
DELETE FROM task_fulfillments;
DELETE FROM task_drafts;
DELETE FROM task_applications;
DELETE FROM tasks;
DELETE FROM post_interactions;
DELETE FROM replies;
DELETE FROM post_files;
DELETE FROM post_tags;
DELETE FROM posts;
DELETE FROM credit_records;
DELETE FROM user_credits;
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

INSERT INTO user_profiles(user_id,nickname,campus,college,bio,interest_tags,skill_tags) VALUES
  (1, '平台管理员', '仙林', '软件学院', '负责认证审核与日常治理。', JSON_ARRAY('治理', '审核'), JSON_ARRAY('协调', '值班')),
  (2, '陈月', '仙林', '软件学院', '常在图书馆，偶尔接顺路小任务。', JSON_ARRAY('跑腿', '摄影'), JSON_ARRAY('前端', '文档')),
  (3, '梁帆', '仙林', '计算机学院', '喜欢折腾设备，也常帮人配环境。', JSON_ARRAY('技术', '二手'), JSON_ARRAY('Linux', '算法')),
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
  (29,2,'POST','demo/sample-29.png','sample-29.png','image/png',2325),
  (30,3,'COMPLETION_PROOF','demo/sample-30.png','sample-30.png','image/png',2307),
  (31,3,'DISPUTE_EVIDENCE','demo/sample-31.png','sample-31.png','image/png',2317),
  (32,3,'MESSAGE','demo/sample-32.png','sample-32.png','image/png',2421);

INSERT INTO campus_verifications(id,user_id,real_name_cipher,student_number_cipher,student_number_hash,school,department,evidence_file_id,status,reviewer_id,reviewed_at) VALUES
  (1, 1, 'wVKMBKooMiSL4swgnhmq6Co2niPh5-DPE0577KDF71m0ymtFPoBJOUw', 'ZdYkDwQVv6PwgkonEmdimCyOnd83q3tiljPA2nToM_D68SssgdE', 'c5af579d65ace46299f4e376fcca2a44d04d9123f0cf5a80fc7763d5d9bc5ecd', '示例大学', '软件学院', 1, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (2, 2, 'gw1u6j_hEDWgscixL8oChUyS_ODSkic_TQ_FpJryjTSyeftn2cNemrg', '8qrTEGUmUfZbMGNqLdJiaQlumrba7ln7FaqIFSE5LG3X1Zqo6sk', '1f0f8d49e6c31fa420e17d98b65388d912db78069ebe38bc67f1b217c2800024', '示例大学', '软件学院', 2, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (3, 3, 'J2yIyBzafHV9cdEx1Ib-7OARMz0aSHe3WSid0ZkWE6nx-TFb7wBfso4', 'Yd6jSqGKUS_Aot-u9EfigH70Zrp_khuMJjU5fNG1nupdxwaVGCY', 'e5e73cfea28df2c8a8cca28b818b0ca8558054cc3d4307b883da5a9607dc3584', '示例大学', '计算机学院', 3, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (4, 4, 'eI1GqoWWTZza-YfTzmgxDPT4RFph4bXL411vD9FjJE97-gwvvKxD-gw', 'D-Dv5_a0VHWpVH6e5w_JS5poW7FdgQJoNV0G43p1sDBIUyn0we8', 'b16b92d0bf8b611c195bd42bc1688affce2ff737fad443fe7b5616ebcc8cf26b', '示例大学', '商学院', 4, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (5, 5, 'SJEoj-8cz23j5obRhg_Cogj5VnYGIv41KthLKSHTYg1iidXZh5Ukf2A', 'vkWJDqDYS44YOOvWcSorkNb3ogJRFP-Kt_vAGuYcm_xsTv5dCco', 'e12fdff6ea4a01917119d0997071336a0c7d73e3fa6b6b1fbbaf4cb9eaa308dd', '示例大学', '新闻传播学院', 5, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (6, 6, 'm5Qq2CkHt4hJQ5qbBOtuStZ77IYtNEAXO10NL7zaX7c9926kLcfIkeo', 'AIz-Gdkhl2uXlk7FEXFqlZCFMsyyiN_gpk3q_xbFAeEoq9khc38', '0393371f2d8c344e0b453c17c986f554727e8662049ede25a58cfdaf8334bee4', '示例大学', '物理学院', 6, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (7, 7, 'b49g93s1-Ao_hRl3pWJPeFULw3GsvW6dx-WnAIU256a5ibvAj-xTTTo', 'M7rFmOFHibXzSEKWQBj3hsf1D7wplx98fcUzcqwYIXU24IJ-vkw', '35545416e94703754740afb92a712b7eb7d6d2e2588d4762f5d7d8e8357923f7', '示例大学', '医学院', 7, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (8, 8, 'V4hDKy2bRdLHTSHMZfLEoRJykhtN7_BQNQUuOEnEPCFI_F80UDuzRC4', '71SNDNAiU72nBytv4DFfjKfwFDsFe_6iEs5glSJnWIVdFT4qWSs', '45faae0e1784d032d9644a084281600bdbcc50846026e2bd213a858ee3e423c7', '示例大学', '外国语学院', 8, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (9, 9, 'tkkIaN3dloO4zOOLsZn828WBrGjH3KAUYfk3ijpCsiqC9y9hLr4wpjU', 'xJVRSAD6iGW4ll6Qxze5Mz6xpXSsU5ye4Q5k-lz9hOpPitg4xhM', 'c8d230abb125b6bb690977f7522200610dc0ff5bdef71078dc9245a636a6a3e1', '示例大学', '地理与海洋科学学院', 9, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (10, 10, '-MIiI1oVAst761M6e-Ppm3FOuWXe98sLcOSiMCq7_KkCKNvAy4CCb3dL', 'DKNm4pFuE_T0GJfD6ovOsUgsOFii6fsMFchwKolSGlq8ozSDj-I', '7ddb78d4df17b21836ebd0e7edb07303e74a6f5b53ffefc677d619fb2b9b7f15', '示例大学', '文学院', 10, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (11, 11, 'gC4zgQ_5o7v9I9PU0p6qnzGDmFCJRNyeVaY_qJLnYHpFJpAiPTQkz5p2', 'azfHSQVfPzfTyf0eXa0PkuskbrHeePO8mNV8fVuqP6bYyrruA90', '2d5d9b2981bdb5ae0ca8901e5f9c0f581d4cdf7395c8a40fb259be2d5bd8f2b2', '示例大学', '法学院', 11, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (12, 12, 'iOhiIv4u-FGuHwx8i0wg5XHMaSRVKTz9ymBeVCWw4zLEbR1EUrrVbg-4', 'YOBei1bpMmJqjTxIIvWbXtf-c8Y1skox3Y4oM-A6Jwvm0AMqqEE', 'ffafca18535251ba2ab7038eaa1ee8b93423951b302039f8ddf23b46174847e9', '示例大学', '环境学院', 12, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (13, 13, 'bmjehMAqu3P9GUg6mX1Me4PVXnsHapnDWvCF_vGjzKr80DvpU8HuVicw', 'QNWypN0ln4Z6z8IJ02GDP8NNf8NIRtW6EgO9jemMVdQGmBPokuw', '0d8228504bcd77f2f634fcec320a84de51c07771a6d88069b9240c4718c72e0c', '示例大学', '工程管理学院', 13, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (14, 14, 'WvvigMrSakwfq-2EcbNCwbLOY5soOoMcnHjDVQBWVw7blNAWH46yZI4i', 'E12WPd6bkHsxw7d-dKmOyhVrKUP9kJQFkylMfx9tFivcf842iV8', 'dfa8b3d80cf491bd3cf0a4344413f01fdbb5d7e2519f97881be614fe6f34655e', '示例大学', '历史学院', 14, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (15, 15, 'kp9HfpXAFei-vaF_ajJNMqcEAfUZxw4mo_zZU8EKi1Q94SCrArV-dm21', 'ZMBIl6CoDDMxyCg3S7IHw8Whlsy0G6dRLhd4quGkeczYuWG9_MM', '09cfe2f1fe613e973e52183df24d3a59ccd3ce1e4f7bf7996a4aea68f6dabd49', '示例大学', '数学学院', 15, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (16, 16, '5_VFTf1jAzxXUi6Ic8EJSMssbjFmLiCuM_yaH4O-e-dr0ornVhkfmNhT', '8VeY5iYpaix2z3X1Q8C76O9Q9vvgPL5pomggFOSr-vCdmrQGT8w', '18b3a162775fe247643ab89599333af949698b2c20b8700f5dcbb3d9b506a87b', '示例大学', '化学化工学院', 16, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (17, 17, 'Q7Ggu7hgOyyna8UWSgwTBG_z_-Hsg5H-JsqB14U9xUkzhXr8tDuakYy9', 'P1Q-XaMwrmSGXx7nVV6fvKDMk9sVNYwivFbsicSGKPMDsUhmx0I', '58d5eaf563af76888ab2343941e187bd18b242ef920936467ec5dfda60e3ca16', '示例大学', '人工智能学院', 17, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (18, 18, 'lmPzSSB-ZdyBzis846HZ3vCOkV4fm5p6yAXFT9uTuNERXhxxIyWNWBAn', 'x0ZlAz9HRu6mgF2YzD09Ak-iyL3T_mURpzFfWgXbqrgZZ5e8MqQ', '39093e72c7f3952610959ed97b15d31a4c2c695e1512095fa0631ffeb816b3ed', '示例大学', '社会学院', 18, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (19, 19, '0awtdUDHRRIvXshpDfXpfMoA-vVD4MVlwkj0UPDUjY5x-z3MxHL9hpQA', '-mG74tBTdeGS0bqUhoofk1af37r78Cbl7DRB8vV1fwXd8B_zKWQ', 'e8c169b47d3abfec7a8d1ce48e5f6c8b78b2866c10d3a431ab490da4efb04233', '示例大学', '生命科学学院', 19, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (20, 20, 'r2mIQD74562p9zXpsggPRWqJ3jR2N_T-IwBsFpSqOiW_9uobL87WMwxK', 'Y9BpEglz5otXIrCtVH9Baqq1cYhTFjf1TCbyhw6TaCAIlwXyfKg', 'cf02f84f2029416791dc6db13e43fb55146ba2ef68998ffa690629989bbf0683', '示例大学', '哲学系', 20, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (21, 21, 'A6B-jUYq8oXt_gOz-0RMKn2Rw_UIY7-XzXFWBeXlb9spLbCWvyLq-KKW', 'aFxLpt7RqR13K4UD-u2Hol7eTYO1xohr_sDX23KQVgX1yNUPy2I', '12ad8f2f3cb22ae48ace587927385e475504fbca10c9c191786fa1b48d821523', '示例大学', '建筑与城市规划学院', 21, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (22, 22, 'LF0vGjLp847_vut3nOilkM0B9Bb40uqxTuYTj0kek0gKT96l3--51yot', 'c0As3DTZQ1iUAQgsOiYZrLzw_iYbRj1o2vpeLQreqkRKvR-X3os', 'e3e56039c71ca2c3c6b6ba9a85bc815d640cc4004a5402d1ff762854a582f0dd', '示例大学', '电子科学与工程学院', 22, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (23, 23, 'o7dXfBg1y9XaVsZyHMRJ8WG1QI6TTT06Ez0qognHXXk6fyk6rDHD3LNI', 'xA2xyor8fNbq1IwFTQtN_Eb-0kGXNGxulmmL0dGrKW-DrPblwJs', 'dd3a523abecb31dc522716270fee84ba5c74b67fb125c4bc8f02191a76263f1b', '示例大学', '教育研究院', 23, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (24, 24, 'F7TAY4a4KZWbXgi7vA9Im2KnDU6Aeqv7dWffxSRs8du1IBFDrF2sdcf2', 'o4VHYkFqBYxCRUnTf02hG5z0h4OJYfWTdkvRntWCO6qNQTMZU1A', '577c36fda2142680c3254dcf33de2015b7de520a9f6fa40fc5d99a5ae1742e2d', '示例大学', '国际关系学院', 24, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (25, 25, 'AjTVu_q5a1D9MexOR-yii2iIMkFNae6-ZN7mmGPNsAIw3prkEVbDLBDw', '1wI6wsyqZIF5GE-wQ-kRglt_OBk0tq2bQCJWCkULRg6gkIfraBk', '0cda3d9131fbb745dad5b40c4ff826b2b979303a6aed4c918ab3c40f270c6405', '示例大学', '天文与空间科学学院', 25, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (26, 26, 'h-a6VYVD4U2tB5UExC-KIYmubh3PPXGTNb2toJwUrdSbeyAl6ytTkgB5', 'Hck35UKtNNtTimgkps2Y87pk7k6RYIEoXim6kMjDDxqnZ_XT3lw', '27c8f96ef659811235a8de37e9bc5f603a1f22dcd5c71fc14d40058eeaffb304', '示例大学', '管理学院', 26, 'VERIFIED', 1, CURRENT_TIMESTAMP),
  (27, 27, 'lNwvFi1Yq2qon5aXiys0HwxenNLWg-1-PvMsIEDfv4cqBgPSbHBaYdB7', 'Wr8jWbcd9IGHRiqEi0CdCKSF8sB5ixhsgzXg8ubPncBvHqj7d1Y', '24c7d84077b6c3568d5ed88ec43acd0ca3c36545b93b277b9f1c8cbefaeec830', '示例大学', '软件学院', 27, 'PENDING', NULL, NULL),
  (28, 28, 'd63759tUnUWW24wqh-QyJUa3TD99RonqrmG40UxuqQK01U1_JO_R7C7Q', 'j16JygD0sBMgyjHu4nxyGybWfV6h8pfBUaGES_VrpdfOZgs_mps', '951a116929586015b406ef61dee4f6787cce6b3c58c849ea72795b35f1eb7d6b', '示例大学', '商学院', 28, 'PENDING', NULL, NULL);

DROP TEMPORARY TABLE IF EXISTS seed_rounds;
CREATE TEMPORARY TABLE seed_rounds (
  round_idx INT PRIMARY KEY
);

INSERT INTO seed_rounds (round_idx) VALUES (0), (1), (2), (3), (4);

DROP TEMPORARY TABLE IF EXISTS seed_post_templates;
CREATE TEMPORARY TABLE seed_post_templates (
  template_id INT PRIMARY KEY,
  title VARCHAR(100) NOT NULL,
  content VARCHAR(200) NOT NULL
);

INSERT INTO seed_post_templates (template_id, title, content) VALUES
(1, '仙林校医院周末能开过敏药吗', '最近花粉过敏，有同学周末去过校医院吗，想确认挂号和取药流程。'),
(2, '出九成新高数教材', '同济高数上下册，笔记不多，仙林面交。'),
(3, '找数模暑期组队伙伴', '想找会建模或写论文的同学，暑假一起准备比赛。'),
(4, '求推荐鼓楼附近安静自习点', '周末去鼓楼校区办事，想顺便找个能坐半天的地方。'),
(5, '请问图书馆储物柜怎么申请', '新学期想租长期柜子，不知道入口和时长。'),
(6, '转让闲置台灯', '宿舍换了新灯，这个还能正常用，带原盒。'),
(7, '找晨跑搭子', '仙林操场工作日早上六点半左右，有人一起吗。'),
(8, '今晚操场散步有人吗', '写了一天代码，想出去走走顺便聊聊天。'),
(9, '课程退补选有人了解吗', '一门公选课时间冲突，想问退补选窗口大概什么时候开。'),
(10, '出闲置计算器', '考试用的卡西欧，外观正常，功能完好。');

INSERT INTO posts (
  id, author_id, title, content, status, reply_count, like_count, mark_count,
  accepted_reply_id, created_at, updated_at
)
SELECT
  sr.round_idx * 10 + spt.template_id AS id,
  MOD(sr.round_idx * 10 + spt.template_id - 1, 29) + 2 AS author_id,
  CASE
    WHEN sr.round_idx = 0 THEN spt.title
    ELSE CONCAT(spt.title, ' #', sr.round_idx * 10 + spt.template_id)
  END,
  spt.content,
  'PUBLISHED',
  0,
  0,
  0,
  NULL,
  DATE_ADD('2026-09-01 09:00:00', INTERVAL ((sr.round_idx * 10 + spt.template_id) - 1) * 6 HOUR),
  DATE_ADD('2026-09-01 09:00:00', INTERVAL ((sr.round_idx * 10 + spt.template_id) - 1) * 6 HOUR)
FROM seed_rounds sr
CROSS JOIN seed_post_templates spt
ORDER BY id;

INSERT INTO post_tags(post_id,tag,slot)
SELECT id, ELT(MOD(id-1,10)+1,'校医院','闲置转让','数模竞赛','自习地点','图书馆',
                            '闲置转让','运动搭子','校园生活','选课','闲置转让'), 0
FROM posts WHERE MOD(id-1,10) <> 7;
INSERT INTO post_tags(post_id,tag,slot)
SELECT id, ELT(MOD(id-1,10)+1,'校园服务','教材','组队','鼓楼','校园服务',
                            '宿舍','校园运动',NULL,'学习交流','学习用品'), 1
FROM posts WHERE MOD(id-1,10) <> 7;

UPDATE posts SET status='PENDING_REVIEW',title='活动签到安排' WHERE id=4;
INSERT INTO post_files(post_id,file_id,sort_order) VALUES(1,29,0);
INSERT INTO replies(id,post_id,author_id,content) VALUES (1,1,3,'周六上午门诊开放，可以先在校内系统查询。');
UPDATE posts SET reply_count=1,accepted_reply_id=1,status='CLOSED' WHERE id=1;
INSERT INTO post_interactions(user_id,target_type,target_id,type) VALUES(4,'POST',1,'MARK'),(2,'POST',1,'LIKE');
UPDATE posts SET mark_count=1,like_count=1 WHERE id=1;

INSERT INTO tasks(id,requester_id,category,matching_mode,title,description,campus,location,delivery_location,
                  deadline,reward_type,reward_description,reward_amount,completion_standard,requires_proof,route_hint,status)
SELECT id, MOD(id-1,25)+2, ELT(MOD(id-1,3)+1,'ERRAND','AGENCY','TUTORING'),
       IF(id IN (2,4) OR MOD(id,2)=0,'APPLICATION','DIRECT_ACCEPT'),
       CONCAT(ELT(MOD(id-1,5)+1,'图书馆取资料','帮交社团报名表','课程签到流程答疑','线性代数习题交流','代取打印材料'),' ',id),
       '请在站内沟通时间和交付细节。','仙林','图书馆服务台',IF(MOD(id-1,3)=0,'教学楼大厅',NULL),
       CURRENT_TIMESTAMP + INTERVAL 7 DAY,
       IF(id <= 4 OR MOD(id,3)=0,'ONLINE',IF(MOD(id,3)=1,'OFFLINE','FREE')),
       IF(id > 4 AND MOD(id,3)=1,'线下当面支付材料费用',NULL),IF(id <= 4 OR MOD(id,3)=0,20,NULL),
       '完成后提交办理结果',1,'到服务台后出示站内取件说明',
       CASE id WHEN 1 THEN 'COMPLETED' WHEN 2 THEN 'IN_PROGRESS' WHEN 3 THEN 'PENDING_REVIEW'
               WHEN 4 THEN 'TERMINATED' WHEN 6 THEN 'CANCELLED' WHEN 7 THEN 'REJECTED'
               ELSE IF(MOD(id-1,5)=2,'PENDING_REVIEW','OPEN') END
FROM posts WHERE id <> 5 ORDER BY id;
INSERT INTO task_drafts(id,requester_id,category,title,campus)
VALUES(5,6,'AGENCY','帮交社团报名表','仙林');
INSERT INTO task_applications(id,task_id,applicant_id,message,status,handled_at)
VALUES(1,2,4,'下午可以办理','ACCEPTED',NOW()),(2,4,6,'可以协助','ACCEPTED',NOW()),
      (3,8,11,'可以在课后过去','PENDING',NULL);
INSERT INTO task_fulfillments(id,task_id,requester_id,provider_id,status,completed_at,closed_at)
VALUES (1,1,2,3,'COMPLETED',NOW(),NOW()),(2,2,3,4,'DISPUTED',NULL,NULL),
       (3,4,5,6,'TERMINATED_PROVIDER_BREACH',NULL,NOW());
UPDATE tasks t JOIN task_fulfillments f ON f.task_id=t.id SET t.current_fulfillment_id=f.id;
INSERT INTO completion_proofs(id,fulfillment_id,submitter_id,description)
VALUES(1,1,3,'资料已经送至服务台'),(2,2,4,'提交办理回执，双方对交付结果有异议');
INSERT INTO completion_proof_files(proof_id,file_id,sort_order) VALUES(1,30,0);
INSERT INTO task_disputes(id,fulfillment_id,task_id,initiator_id,initiator_role,reason,status,
                          ruling,ruling_note,handler_id,handled_at)
VALUES(1,2,2,3,'REQUESTER','请核对回执上的登记结果','OPEN',NULL,NULL,NULL,NULL),
      (2,3,4,5,'REQUESTER','约定期限内未履约','RESOLVED','PROVIDER_BREACH','已核对交付记录，款项退回',1,NOW());
INSERT INTO task_dispute_files(dispute_id,file_id,uploader_id,note) VALUES(1,31,3,'现场交付记录');
INSERT INTO fulfillment_histories(fulfillment_id,operator_id,event_type,from_status,to_status)
VALUES(1,3,'DIRECT_ACCEPTED',NULL,'IN_PROGRESS'),(1,3,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION'),
      (1,2,'COMPLETION_CONFIRMED','PENDING_CONFIRMATION','COMPLETED'),
      (2,3,'APPLICATION_ACCEPTED',NULL,'IN_PROGRESS'),
      (2,4,'PROOF_SUBMITTED','IN_PROGRESS','PENDING_CONFIRMATION'),
      (2,3,'DISPUTE_OPENED','PENDING_CONFIRMATION','DISPUTED'),
      (3,5,'APPLICATION_ACCEPTED',NULL,'IN_PROGRESS'),
      (3,5,'DISPUTE_OPENED','IN_PROGRESS','DISPUTED'),
      (3,1,'DISPUTE_RESOLVED','DISPUTED','TERMINATED_PROVIDER_BREACH');
INSERT INTO reviews(id,fulfillment_id,task_id,reviewer_id,reviewee_id,reviewee_role,rating,comment)
VALUES (1,1,1,2,3,'PROVIDER',5,'交接细致，准时送达');

INSERT INTO content_review_tickets(target_type,target_id,author_id,text_snapshot,hit_reason)
SELECT 'TASK',id,requester_id,JSON_OBJECT('title',title,'description',description),'签到' FROM tasks
WHERE status='PENDING_REVIEW';
INSERT INTO content_review_tickets(target_type,target_id,author_id,text_snapshot,hit_reason)
SELECT 'POST',p.id,p.author_id,JSON_OBJECT('title',p.title,'content',p.content,'tags',
       (SELECT JSON_ARRAYAGG(tag) FROM post_tags WHERE post_id=p.id)),'签到'
FROM posts p WHERE p.status='PENDING_REVIEW';
INSERT INTO content_review_tickets(target_type,target_id,author_id,text_snapshot,hit_reason,status,handler_id,
                                   decision_note,handled_at)
SELECT 'TASK',id,requester_id,JSON_OBJECT('title',title),'待审代办','REJECTED',1,'请补充真实需求',NOW()
FROM tasks WHERE id=7;

INSERT INTO conversations(id,user_a_id,user_b_id,last_message_at) VALUES(1,2,3,NOW());
INSERT INTO messages(id,conversation_id,sender_id,type,content,file_id,context_type,context_id)
VALUES(1,1,2,'TEXT','材料放在图书馆服务台，请核对。',NULL,'TASK',1),
      (2,1,3,'IMAGE','办理回执',32,NULL,NULL);
UPDATE conversations SET last_message_id=2 WHERE id=1;
INSERT INTO conversation_participants(conversation_id,user_id,last_read_message_id,last_read_at)
VALUES(1,2,1,NOW()),(1,3,2,NOW());
INSERT INTO user_blocks(blocker_id,blocked_id) VALUES(29,30);

INSERT INTO moderation_decisions(id,target_type,target_id,handler_id,action,decision_note,target_user_id)
VALUES(1,'POST',1,1,'DISMISSED','内容符合社区规则',2);
INSERT INTO reports(reporter_id,target_type,target_id,target_owner_id,reason,description,evidence_snapshot,
                    evidence_file_ids,status,moderation_decision_id,handled_at)
SELECT 5,'POST',p.id,p.author_id,'请核对图片','请确认配图是否与校园问诊有关。',
       JSON_OBJECT('title',p.title,'content',p.content,'tags',
                   (SELECT JSON_ARRAYAGG(tag) FROM post_tags WHERE post_id=p.id),'status',p.status),
       JSON_ARRAY(29),'DISMISSED',1,NOW()
FROM posts p WHERE p.id=1;
INSERT INTO reports(reporter_id,target_type,target_id,target_owner_id,reason,description,evidence_snapshot,
                    evidence_file_ids,status,moderation_decision_id,handled_at)
VALUES(2,'MESSAGE',2,3,'核对材料来源','对方在对话中发送了待核实的材料图片。',JSON_OBJECT('messages',JSON_ARRAY(
       JSON_OBJECT('id',1,'senderId',2,'content','材料放在图书馆服务台，请核对。'),
       JSON_OBJECT('id',2,'senderId',3,'content','办理回执'))),JSON_ARRAY(32),'PENDING',NULL,NULL);

INSERT INTO payment_orders(id,order_no,biz_type,biz_id,payer_id,payee_id,amount,status,settled_at,refunded_at)
SELECT id,CONCAT('DEMO-ESCROW-',id),'TASK_ESCROW',id,requester_id,IF(id=1,3,NULL),reward_amount,
       CASE WHEN id=1 THEN 'SETTLED' WHEN status IN ('TERMINATED','CANCELLED','REJECTED') THEN 'REFUNDED'
            ELSE 'FROZEN' END, IF(id=1,NOW(),NULL),IF(status IN ('TERMINATED','CANCELLED','REJECTED'),NOW(),NULL)
FROM tasks WHERE reward_type='ONLINE';

DROP TEMPORARY TABLE IF EXISTS seed_ledger;
CREATE TEMPORARY TABLE seed_ledger (
  seq INT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT, order_id BIGINT, type VARCHAR(30), delta INT,
  frozen INT, biz_type VARCHAR(50), biz_id BIGINT, remark VARCHAR(100)
);
INSERT INTO seed_ledger(user_id,type,delta,frozen,biz_type,biz_id,remark)
SELECT user_id,'INITIAL_VERIFICATION',100,0,'VERIFICATION',id,'首次实名认证' FROM campus_verifications WHERE status='VERIFIED';
INSERT INTO point_check_ins(user_id,check_in_date,reward_amount) VALUES(2,CURRENT_DATE,5);
INSERT INTO seed_ledger(user_id,type,delta,frozen,biz_type,remark) VALUES(2,'DAILY_CHECK_IN',5,0,'CHECK_IN','每日签到');
INSERT INTO seed_ledger(user_id,order_id,type,delta,frozen,biz_type,biz_id,remark)
SELECT payer_id,id,'ESCROW_FREEZE',-amount,amount,'TASK',biz_id,'任务冻结' FROM payment_orders ORDER BY id;
INSERT INTO seed_ledger(user_id,order_id,type,delta,frozen,biz_type,biz_id,remark)
SELECT payer_id,id,'ESCROW_REFUND',amount,-amount,'TASK',biz_id,'任务退款' FROM payment_orders WHERE status='REFUNDED';
INSERT INTO seed_ledger(user_id,order_id,type,delta,frozen,biz_type,biz_id,remark)
SELECT payer_id,id,'ESCROW_SETTLE',0,-amount,'TASK',biz_id,'托管划出' FROM payment_orders WHERE status='SETTLED';
INSERT INTO seed_ledger(user_id,order_id,type,delta,frozen,biz_type,biz_id,remark)
SELECT payee_id,id,'ESCROW_SETTLE',amount,0,'TASK',biz_id,'履约到账' FROM payment_orders WHERE status='SETTLED';
INSERT INTO point_transactions(user_id,payment_order_id,type,balance_delta,frozen_delta,balance_after,frozen_after,
                               biz_type,biz_id,remark)
SELECT user_id,order_id,type,delta,frozen,SUM(delta) OVER w,SUM(frozen) OVER w,biz_type,biz_id,remark
FROM seed_ledger WINDOW w AS (PARTITION BY user_id ORDER BY seq) ORDER BY seq;
INSERT INTO point_accounts(user_id,balance,frozen_balance)
SELECT u.id,COALESCE(SUM(t.balance_delta),0),COALESCE(SUM(t.frozen_delta),0)
FROM users u LEFT JOIN point_transactions t ON t.user_id=u.id GROUP BY u.id;

INSERT INTO credit_records(user_id,event_type,change_value,score_after,reason,source_type,source_id)
SELECT user_id,'FIRST_VERIFIED',5,75,'首次实名','VERIFICATION',id FROM campus_verifications WHERE status='VERIFIED';
INSERT INTO credit_records(user_id,counterparty_id,event_type,change_value,score_after,reason,source_type,source_id)
VALUES(2,3,'FULFILLMENT_COMPLETED_REQUESTER',2,77,'履约完成','FULFILLMENT',1),
      (3,2,'FULFILLMENT_COMPLETED_PROVIDER',4,79,'履约完成','FULFILLMENT',1),
      (3,2,'REVIEW_POSITIVE_5',3,82,'收到五星评价','REVIEW',1),
      (6,5,'DISPUTE_BREACH',-15,60,'履约违约','DISPUTE',2);
INSERT INTO user_credits(user_id,score,level)
SELECT id,score,CASE WHEN score>=90 THEN 'EXCELLENT' WHEN score>=80 THEN 'GREAT'
                     WHEN score>=70 THEN 'GOOD' WHEN score>=60 THEN 'FAIR' ELSE 'POOR' END
FROM (SELECT u.id,70+COALESCE(SUM(r.change_value),0) AS score
      FROM users u LEFT JOIN credit_records r ON r.user_id=u.id GROUP BY u.id) scores;

INSERT INTO notifications(receiver_id,type,title,content,related_type,related_id)
VALUES(3,'FULFILLMENT_COMPLETED','任务已完成','发布者已确认完成。','FULFILLMENT',1),
      (3,'REVIEW_RECEIVED','收到新的履约评价','对方给出了五星评价。','REVIEW',1);
COMMIT;
