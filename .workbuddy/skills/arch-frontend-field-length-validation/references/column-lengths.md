# arch-center 已知表列长（供前端字段校验使用）

来源：MySQL `ARCH_MANAGER`（root/1234，utf8mb4）`DESCRIBE`。varchar(N) 按字符计，与 JS `.length` 1:1 对应。
若线上库与下表不一致，以 live DESCRIBE 为准（重跑 pymysql 脚本）。

## relic_info（遗迹基本信息）
| 列 | 类型 | 前端可编辑字段(name) | 校验上限 |
|----|------|------|------|
| RELIC_NAME | varchar(5) | name | 5 |
| ERA | varchar(10) | period(年代) | 4 位数字规则（业务约束，非长度） |
| PLANE_SHAPE | varchar(10) | plan | 10 |
| PROFILE_SHAPE | varchar(10) | section | 10 |
| OPEN_LAYER | varchar(20) | openLayer | 20 |
| EXCAV_METHOD | varchar(20) | excavMethod | 20 |
| DISTURB_SITUATION | varchar(200) | disturbSituation | 200 |
| ACCUM_FEATURE | varchar(500) | accumFeature | 500 |
| RELIC_RELATION | varchar(500) | relicRelation | 500 |
| RELIC_CODE | varchar(20) | （只读/主键） | 不参与 |
| TRENCH_CODE | varchar(20) | （只读/下拉） | 不参与 |
| YEAR | year(4) | （只读/数值） | 不参与 |

## trench_info（探方基本信息）
| 列 | 类型 | 说明 |
|----|------|------|
| EXCAV_PROCESS | varchar(1000) | 发掘经过（基本信息 textarea，前端上限 1000） |
| 其余年度/发掘区/编号/负责人 | — | 只读，不参与 |

## 五类探方子表（登记项）
- REGISTER: REG_CODE20/SAMPLE_UNIT50/SAMPLE_NAME20/COLLECTOR20/REMARK30
- SMALL_FIND: FIND_CODE20/ARTIFACT_NAME100/RTK_CODE20/REMARK30
- DRAWING: DRAWING_CODE20/DRAWING_NAME20/SCALE10/DRAWING_METHOD10/DRAFTSMAN10/REMARK30
- PHOTOGRAPH: PHOTO_CONTENT20/CAMERA_TYPE10/PHOTO_CODE20/PHOTO_DIR10/WEATHER10/PHOTOGRAPHER20/REMARK30
- RTK: RELATED_CODE20/OPEN_LAYER10/COORD20/POINT_NAME20/REMARK30
