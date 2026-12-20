# Order To Cook: Plus

Unofficial community extension for **Order To Cook** (下单了).
Not affiliated with, sponsored by, or endorsed by the original author.

---

## What it does

Order To Cook only seats customers on its own chair block. This mod lets the restaurant use
**chairs, stools, benches and sofas from other mods** as seats — without touching the blocks
themselves. No model swapping, no replaced collision, no free blocks.

Both Forge 1.20.1 and NeoForge 1.21.1 include a cash register for sharing restaurant earnings.

## 中文说明

《下单了》的顾客只认它自己的椅子。本模组让餐厅可以直接使用**其他模组的椅子、凳子、长椅、沙发**
作为座位，并且不改动方块本身——不替换模型、不替换碰撞、也不会凭空产出别的模组的方块。

### 用法

1. **名牌在上，《下单了》椅子在下**，同列相邻摆放合成「**座位铭牌**」（创造模式在《下单了》标签页）
2. 手持铭牌**右键**其他模组的椅子 → 登记为餐厅座位
3. **再次右键** → 每次旋转 90°，屏幕中下方提示当前朝向
4. **潜行 + 右键** → 取消登记
5. 空手右键椅子仍然是坐下，原行为不变

判定范围按方块 ID 匹配：`chair` / `stool` / `bench` / `seat` / `sofa` / `couch` / `settee`。
手持铭牌点击任何方块都不会触发方块自身的交互，只会在不可登记时给出提示。

### 支持版本

| Minecraft | Loader | Jar |
|---|---|---|
| 1.20.1 | Forge | `otcplus-1.20.1-forge-1.0.0.jar` |
| 1.21.1 | NeoForge | `otcplus-1.21.1-neoforge-1.0.0.jar` |

两个版本都包含座位铭牌和收银机。请在客户端和服务端使用相同版本，安装对应加载器的《下单了》1.3.6 至 1.4.0 之前的兼容版本。

### 复古收银机

- 标题显示绑定的打单机编号，悬停可查看编号说明。
- 收银机采用 3×3 有序合成。首行中间放玻璃或玻璃板，其余两格留空。第二行从左到右放铁锭、红石粉、铁锭，第三行放木板、箱子、木板。木板可混用。
- 放在实心方块或柜台上。放置时自动绑定 5 格内最近的打单机，继承店主，多台共用账本。首次绑定无法确认离线店主时，等店主上线后右键重试。周围无打单机时，首位右键者认领个人钱箱，同一维度同一玩家共用个人余额。
- 空手潜行右键打单机提交入店申请。店主在收银机「店员管理」审批。点击加减调整 1%，按住 Shift 调整 5%，剩余份额归店主。0% 仍是店员，移除后保留旧余额。
- 黄铜金额窗显示上一单分账前合计，数字随宽度缩放。胡桃木界面的小票列出餐费、顾客小费和女仆小费。未安装女仆餐厅营业中时只显示餐费和顾客小费。顾客小费已包含在下单了的结算金额中。女仆餐厅营业中 0.3.8 的好感度奖励按分红比例入账，同一订单号和币种的奖励合并到上一单。个人存取不改金额窗。收银机不再重复播报收益。
- 订单收入和额外奖励按比例记入个人账户。奖励不重复计入单数。每种货币分别记账，零头保留。背包全部存入会扫描快捷栏和主背包共 36 格，存入当前币种的普通货币。自定义名称或特殊数据的物品不自动存入。
- 单击面额按钮取一枚，Shift + 单击最多取一组，优先合并已有堆叠，再填空格。全部取出仍按大面额优先。背包不足只扣实际放入的数量。SDM 模式支持钱包全额存入及取出，按钱包实际变动记账。
- 拆除最后一台收银机保留账本，未绑定时由下单了原样发放。切回原币种可取旧余额。

### 旧版升级

先备份存档。客户端和服务端都只保留一个新版 OtcPlus，移出旧 OtcPlus 和独立收银机。合并版使用 otcplus:cash_register，为旧注册名提供 Forge 缺失映射，继续读取各维度原有的 order_cash_register.dat。请先在存档副本中核对方块、绑定和余额。

详见 [双版本检查记录](docs/forge-0.2.0-review.md)。

### Sable / 机械动力：航空学

餐厅开在物理结构上时：

- 顾客座椅留在结构的 plot 坐标系内，由 Sable 负责投影与跟随，**不做任何手动位移**
  （这一条很关键：把座椅改写进世界坐标会让它逐帧抖动）
- 顾客头顶的名字标签不显示，与《下单了》自己的椅子在结构上的表现一致
- `/ordertocook newnpc`、`/ordertocook neworder` 在结构上能正确扫描到打单机
- **玩家落座完全交给椅子自身**，不插手已有的 Sable 兼容（例如机械动力坐垫）

## How it works

Order To Cook decides "is this a chair" by comparing the block at a position with its own chair
block, in a dozen separate places. Instead of rewriting each comparison, this mod intercepts the
moment it reads a block state and answers with an equivalent OTC chair state carrying the
registered facing. Every downstream check — empty-seat search, seat spawning, seat validity,
customer direction, plate placement — then passes unchanged.

The block itself is never modified, which is why destroying a tagged chair simply drops that chair.

## Building

Third-party dependency jars are **not** distributed with this repository. Place them into each
project's `libs/` before building (they are git-ignored):

| File | Contents |
|---|---|
| `libs/ordertocook.jar` | Order To Cook, matching loader and Minecraft version |
| `libs/geckolib.jar` | GeckoLib (OTC block entities extend `GeoBlockEntity`) |
| `libs/sable.jar`, `libs/sable-companion.jar` | 1.21.1 only, optional Sable integration |

`neoforge-1.21.1` requires a Java 21 toolchain. If the machine has no JDK 21, point Gradle at one:

```properties
org.gradle.java.installations.paths=/path/to/jdk21
```

Build:

```bash
# 1.20.1 Forge (JDK 17)
cd forge-1.20.1 && ./gradlew build

# 1.21.1 NeoForge (JDK 21 toolchain)
cd neoforge-1.21.1 && ./gradlew build
```

## License

Copyright (c) IceWolf. OtcPlus, including its cash register code and artwork, is licensed under GPL-3.0. See [LICENSE](LICENSE).
