# OtcPlus 0.2.1 双版本检查记录

以 OtcPlus 8face50 为基线，合入压缩包的 Forge 1.20.1 源码和资源。使用 Java 17、Forge 47.2.0 和现有 Gradle 包装器。压缩包里的成品 JAR 不参与编译。NeoForge 1.21.1 使用 Java 21，并通过独立的菜单、网络、存档和渲染接口接入。两端共用 common 下的存取款逻辑和测试。

## 已处理

- 收银机共用 OtcPlus 入口、物品注册表和 Mixin 配置。座位同步包只允许服务端下发，客户端先按距离筛选，再读取已加载区块。构建排除已停用的换皮源码。
- 钱箱读取服务端同步的币种，修复原界面一直发送空币种的问题。币种改变后重建按钮。服务端仍校验菜单编号、距离、成员身份、币种和分红比例。
- 绑定读取打单机公开的 getMachineId 和 snapshotStats().owner()。配置和原版给币直接调用下单了的方法。额外奖励读取公开的 machineId()，方法返回时清理线程临时数据。
- 已核对本机下单了 1.3.6 的字节码。TakeoutBagItem 的 trySubmitDelivery、settleDirectly、completeDelivery，以及 CustomerEntity 和 OrderNpcManager 的两处奖金方法各有一次给币调用。升级依赖时须复核。

## 本地验证

在 forge-1.20.1 下运行 gradlew.bat --offline clean build。构建包含 ledgerCheck，覆盖按比例分账、零头、奖励单数、多币种、拒绝透支和存取档。另可执行 gradlew.bat --offline ledgerCheck -PledgerFile=账本副本绝对路径，只读旧账本，将三个旧金额字段按预期转换为 otc 子项后比较完整 NBT。测试实例的旧账本副本已通过。NeoForge 1.21.1 使用 Java 21 独立构建通过。

## 待验证和优化

1. 在存档副本中验证旧方块实体、物品栏、绑定、余额、座位朝向。账本测试没有覆盖 Forge 实际载入区块和注册名映射。
2. 两人测试到店、外卖、奖励、满背包、拆除重绑、重新登录。另测专用服务器和抽屉渲染。
3. SDM 未能确认转账时会在该账户 pending 下记录钱包原余额和有符号的存入额，并暂停这一个币种的存取。管理员需先核对钱包与账本并备份存档，核清差额后再清除此条记录。实机钱包仍需联调。
4. 收银机界面和部分反馈仍是中文直写，建议移入语言文件。座位路径子串会匹配 workbench，建议加入排除标签。
5. 收银机和原工程统一为 IceWolf / GPL-3.0。两端模型从 tools/register.cjs 生成，改动脚本后用 Node 22.15+ 重新生成资源。
