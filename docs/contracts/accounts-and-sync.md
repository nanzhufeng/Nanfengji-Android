<!-- nanfengji-contract-role: contract -->
> 当前领域合同：适用范围以合同索引为准；[合同索引](README.md)。

# 账号与加密同步合同

本地记账不强制依赖账号。账号、恢复码、云同步、头像及手机认证能力按实际配置和状态开放；配置项或代码存在不是登录/同步通过证据。手机号认证的构建开关由可选配置控制，不写默认已启用。

云同步协调器拥有账号/恢复码/同步状态，Worker只调度；本地指纹、已知远端revision和实际远端revision共同决定上传、下载或冲突。双方变化不能猜一方覆盖，冲突须按现有明确流程处理。加密负载和vault密钥包裹由现有Crypto持有，秘密不写入文档、备份明文说明或日志。

密钥、恢复码与API配置不在本次合同盘点读取。真实登录、账号切换、恢复码和跨设备同步必须有对应真实服务证据；没有重验就保留NOT RUN，不引用历史登录截图宣称当前新包已验收。

依据：[协调器](../../app/src/main/java/com/nanzhufeng/expensecapture/data/cloud/NanfengCloudSyncCoordinator.kt)、[同步策略](../../app/src/main/java/com/nanzhufeng/expensecapture/data/cloud/NanfengCloudSyncPolicy.kt)、[加密](../../app/src/main/java/com/nanzhufeng/expensecapture/data/cloud/NanfengCloudCrypto.kt)、[配置开关](../../app/build.gradle.kts)、[协调回归](../../app/src/test/java/com/nanzhufeng/expensecapture/data/cloud/NanfengCloudSyncCoordinatorTest.kt)。动态服务验收只读[状态](../PROJECT_STATUS.md)。

若已登录设备发现云端版本领先，先验证当前账号、文档身份、格式、密文哈希与AES-GCM，再比较完整结构化内容指纹。与本机完全相同，仅补记已验证版本/指纹/时间，不重复上传或恢复；内容不同仍按原冲突/远端更新守卫处理。提交成功但回读或本机确认中断不得在下次把相同内容当成双端冲突；取消时清零本次解密字节，校验失败不推进基线。
