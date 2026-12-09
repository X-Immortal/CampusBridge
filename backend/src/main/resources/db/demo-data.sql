INSERT INTO users(id,email,password_hash) VALUES
  (1,'demo@campusbridge.test','$2b$10$rk2W6GF1sjrBYVCSl68JzeATmqgVqs0ncTQvF2n3HKPdW3s42ln42'),
  (999,'unverified@campusbridge.test','$2b$10$rk2W6GF1sjrBYVCSl68JzeATmqgVqs0ncTQvF2n3HKPdW3s42ln42');
INSERT INTO user_profiles(user_id,nickname,campus,college) VALUES
  (1,'演示同学','主校区','软件工程学院'),(999,'未认证演示同学','主校区','软件工程学院');
INSERT INTO files(id,uploader_id,purpose,relative_path,file_name,content_type,size)
VALUES(1,1,'VERIFICATION','demo/sample-1.png','sample-1.png','image/png',2340);
INSERT INTO campus_verifications(id,user_id,real_name_cipher,student_number_cipher,student_number_hash,
                                 school,department,evidence_file_id,status,reviewed_at)
VALUES(1,1,'mHkpQ-apGPjzKNqI-OSZUxNewXLusZGeU-g6Bqyjp3-tVmRhdqvVVA','wfxzjbf3gSs53HMzMqzugDjfQkjDY4rd5HGp8lXaTJAbNlVHxeA','c5af579d65ace46299f4e376fcca2a44d04d9123f0cf5a80fc7763d5d9bc5ecd',
       '示例大学','软件工程学院',1,'VERIFIED',CURRENT_TIMESTAMP);
INSERT INTO user_credits(user_id,score,level) VALUES(1,75,'GOOD'),(999,70,'GOOD');
INSERT INTO credit_records(user_id,event_type,change_value,score_after,reason,source_type,source_id)
VALUES(1,'FIRST_VERIFIED',5,75,'首次实名','VERIFICATION',1);
INSERT INTO point_accounts(user_id,balance) VALUES(1,100),(999,0);
INSERT INTO point_transactions(user_id,type,balance_delta,balance_after,frozen_after,biz_type,biz_id,remark)
VALUES(1,'INITIAL_VERIFICATION',100,100,0,'VERIFICATION',1,'首次实名奖励');
INSERT INTO user_follows(follower_id,followee_id) VALUES(1,999),(999,1);
INSERT INTO posts(id,author_id,title,content,reply_count) VALUES
  (1,1,'图书馆自习区有插座吗？','准备带电脑去写作业，想找离插座近的位置。',2);
INSERT INTO replies(id,post_id,author_id,content,like_count) VALUES
  (1,1,999,'二楼靠窗一排有插座，进门向左走。',1);
INSERT INTO replies(id,post_id,author_id,parent_reply_id,root_reply_id,content) VALUES
  (2,1,1,1,1,'找到了，谢谢！');
UPDATE posts SET pinned_reply_id=1 WHERE id=1;
INSERT INTO post_interactions(user_id,target_type,target_id,type) VALUES(1,'REPLY',1,'LIKE');
