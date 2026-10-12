<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 图片导入复核草稿持久化 Implementation Plan

> **For agentic workers:** 当前会话内联执行；用户要求单主代理，禁止新增子代理。每项只跑定向测试。

**Goal:** 让本机图片导入复核草稿跨 App 重启与覆盖安装恢复，同时保持确认前零写账。

**Architecture:** 独立 `SharedPreferences` 存储序列化的导入报告快照、复核草稿和选中日期。UI 通过既有 `ImageImportReviewEngine` 重建报告；应用层只在确认成功或取消时删除草稿。该存储不接入完整备份。

**Tech Stack:** Kotlin、kotlinx.serialization-json、SharedPreferences、Jetpack Compose、JUnit。

## Global Constraints

- 不新增 Room 表、不升级 Room v15、不修改完整备份格式。
- 不根据差额猜测事件；恢复只重建已保存的用户复核草稿。
- 草稿不是正式流水，确认前不能写入账本、统计、商户学习或最终证据。
- 只在 `emulator-5554` 覆盖安装；禁止清数据与 `connectedDebugAndroidTest`。

---

### Task 1: 本机草稿序列化存储

**Files:**

- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImageImportReviewDraftStore.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/ImageImportReviewDraftStoreTest.kt`

**Interfaces:**

```kotlin
data class ImageImportReviewDraftSession(
    val sourceReport: ImportReport,
    val draft: ImageImportReviewDraft,
    val selectedDay: LocalDate?
)

interface ImageImportReviewDraftStore {
    fun load(): ImageImportReviewDraftSession?
    fun save(session: ImageImportReviewDraftSession)
    fun clear()
}
```

- [ ] 写失败测试：保存含人工补录与候选裁决的 session 后，`load()` 重建相同的报告证据、草稿和日期；`clear()` 后返回空。
- [ ] 在 ASCII 镜像运行 `:app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewDraftStoreTest --no-daemon`，预期因存储类型不存在失败。
- [ ] 以 `kotlinx.serialization-json` 实现 DTO 编码；枚举值解析失败时安全拒绝该草稿并清除损坏内容，不能伪造流水。
- [ ] 再跑同一目标测试，预期通过。

### Task 2: 页面与应用生命周期接线

**Files:**

- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/ImageImportReviewUiState.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/ImageImportReviewUiStateTest.kt`

- [ ] 写失败测试：由 session 恢复的 UI state 保留人工补录和选中日期。
- [ ] 在 ASCII 镜像运行目标状态测试，预期缺少 session 转换方法失败。
- [ ] 在 `Application` 暴露独立草稿存储；设置页进入/更新复核时保存，恢复时优先打开保存的状态。
- [ ] App 启动时使用保存 state 的 `reviewResult.report` 作为最近导入报告；有草稿时阻止新图片导入。
- [ ] 最终确认写入成功、取消导入和清空导入报告时清除草稿；复核完成回到确认页时不得清除。
- [ ] 运行两个目标测试，预期通过。

### Task 3: 编译与设备恢复验证

**Files:**

- Modify: `docs/local-build-and-device-check.md`

- [ ] 中文工作区运行 `:app:compileDebugKotlin :app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon`。
- [ ] 覆盖安装 `emulator-5554`；只用同一张长图补录一条，重启 App 后确认草稿仍显示且流水数/统计未变。
- [ ] 在验证文档记录“本机恢复已验证；不进入完整备份”的边界。

## 自检

- Session 只保存复核输入与可解释报告快照，不保存或迁移原图 URI、系统授权或 MediaStore 标识。
- 新导入不会覆盖未完成会话；最终确认成功与明确取消是唯一清理路径。
- 全部验证不运行 `connectedDebugAndroidTest`。
