# 任务字段与发布规则

| 字段 | 正式发布规则 |
| --- | --- |
| category | ERRAND、AGENCY 或 TUTORING |
| matchingMode | DIRECT_ACCEPT 或 APPLICATION。跑腿代取默认先到先得，事务代办和学习辅导默认申请挑人 |
| title | 必填，最多 100 字 |
| description | 必填，最多 2000 字 |
| campus | 从仙林、鼓楼、浦口、苏州中选择 |
| location | 必填，最多 120 字 |
| deliveryLocation | 跑腿代取建议填写，最多 120 字 |
| deadline | 必填，招募截止时间晚于提交时刻 |
| deliveryDeadline | 必填，交付截止时间晚于招募截止，且在首次提交后 30 天内 |
| rewardType | FREE、ONLINE 或 OFFLINE |
| rewardAmount | ONLINE 必填正整数元，冻结等额积分。FREE 与 OFFLINE 留空 |
| rewardDescription | OFFLINE 必填，最多 200 字 |
| completionStandard | 必填，最多 500 字 |
| requiresProof | 必填布尔值，提示是否建议提交图文凭证 |
| routeHint | 私密交付提示，选填，最多 300 字。可填写取件码、交付口令和联系方式，按账号权限可见 |

草稿允许缺项和历史截止时间。正式发布强制检查公开文本及站外联系方式。PASS 进入 OPEN，REVIEW 进入 PENDING_REVIEW，两个状态均冻结 ONLINE 托管积分。REJECT 拒绝提交。

招募期内没有有效申请时可编辑需求，报酬类型与金额固定。发布者可撤回待审任务或取消招募，线上托管报酬退回发布者。

另发类似任务时，可沿用原需求并调整报酬。重新确定招募和交付期限，核对本次任务适用的私密交付提示。新任务使用独立编号，原任务的申请、审核和账务记录仍归原任务。
