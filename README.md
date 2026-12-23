# Order To Cook: Plus

Unofficial community extension for **Order To Cook** (下单了).
Not affiliated with, sponsored by, or endorsed by the original author.

---

## What it does

Order To Cook only seats customers on its own chair block. This mod lets the restaurant use
**chairs, stools, benches and sofas from other mods** as seats — without touching the blocks
themselves. No model swapping, no replaced collision, no free blocks.

Both versions include dine-in ratings, restaurant upgrades and a cash register for sharing earnings.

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

### 支持版本（正式版）

| Minecraft | Loader | Jar |
|---|---|---|
| 1.20.1 | Forge | `otcplus-1.20.1-forge-1.2.0.jar` |
| 1.21.1 | NeoForge | `otcplus-1.21.1-neoforge-1.2.0.jar` |

两个版本都包含座位铭牌和收银机。请在客户端和服务端使用相同版本，安装对应加载器的《下单了》1.3.6 至 1.4.0 之前的兼容版本。

### 经营有道（1.2.0）

打开打单机，在左侧选择「经营手册」。不需要合成、绑定或另放方块。手册上方沿用打单机的单行摘要。左页可切换「永久升级」和「短期增益」，每栏显示 5 个项目，项目更多时可滚动鼠标或拖动滚动条。上下方向键选择项目，Page Up 和 Page Down 翻页。右页显示选中项目的效果、费用和购买按钮。店主可核对扣款明细后再次点击确认购买。Esc 取消确认或返回打单机。请同时更新服务端和客户端。

六项基础永久升级和四项可选的女仆经营升级各有 5 级。每级依次花费 100、300、800、2000、5000 单位当前货币，同时消耗 10、30、80、200、500 好评点。

| 永久升级 | 每级效果 | 满级效果 |
|---|---|---|
| 舒适等候 | 耐心基准提高 5% | +25% |
| 熟客关系 | 四星门槛降低 2 个百分点，五星门槛降低 1 个百分点 | 四星 50%，五星 75% |
| 品牌价值 | 基础餐费提高 5% | +25% |
| 优质服务 | 送餐时达到四星及以上，顾客给小费的概率提高 3 个百分点 | +15 个百分点 |
| 宴席接待 | 全单共 7～12、13～18、19～24、25 份及以上时，餐费分别提高 2%、4%、6%、8% | 分别 +10%、20%、30%、40% |
| 金牌口碑 | 最终五星评价额外获得 1 好评点的概率提高 10 个百分点 | 50% |

同时使用支持联动的《女仆餐厅：营业中》和 OtcPlus 时，经营手册的「永久升级」列表末尾会增加四项女仆升级。升级随餐厅保存，换班或更换女仆不会丢失，未安装兼容版本时隐藏这四项并保留等级。

| 女仆经营 | 每级效果 | 满级效果 |
|---|---|---|
| 迎宾礼仪 | 女仆成功接待散客时，减免接待前满意度损失的 10% | 损失减半，订单期限不变 |
| 轻盈步伐 | 女仆执行营业任务时移速提高 5% | +25%，不改变厨具速度 |
| 贴心侍奉 | 有好感等级的女仆成功送达堂食时，小费概率提高 3 个百分点 | 好感 1～3 级分别为 30%、35%、45%，小费金额不变 |
| 精打细算 | 女仆打包外卖时节省一份皮革的概率提高 5 个百分点 | 25%，仍需备有材料 |

短期增益各持续 12000 游戏刻，正常速度下为 10 分钟。不同项目可同时生效，分别倒计时。相同项目需要到期后再开。

| 短期增益 | 效果 | 每次费用 |
|---|---|---|
| 迎宾茶 | 耐心基准提高 15% | 5 好评点 |
| 名厨坐镇 | 基础餐费提高 20% | 20 好评点 |
| 贴心服务 | 顾客给小费的概率提高 20 个百分点 | 150 单位当前货币 |
| 口碑热潮 | 最终五星评价额外获得 1 好评点 | 300 单位当前货币 |

- 堂食顾客到店时确定升级与增益，之后才接待、增益到期或重新读档，都保留到店时的效果。外卖维持原规则。
- 品牌价值、宴席接待与名厨坐镇按基础餐费相加，合计上限 +75%。不足一枚的部分按小数大小决定进位概率，同一顾客的进位结果随存档保存。顾客小费和女仆好感奖励不参与餐费加成。
- 小费概率合计最高 100%。金牌口碑与口碑热潮可以叠加，顾客用餐结束时以最终星级结算。五星基础 3 点，最高可得 5 点，累计好评只记一次。
- 散客接待前的等待损失按耐心基准折算，备餐阶段消耗前 20 点满意度所需的时间按同一比例增加，增幅合计最高 40%。这一阶段最多占完整时限的 80%，订单到期时间不变。消费好评点不减少累计好评。
- 购买升级时依次使用本店公款、绑定收银机的店主个人余额和背包。跨账户合计不足一枚的零头留在账上。确认前显示扣款明细，资金不足或扣款分配变化时不扣款。没有绑定收银机时只使用背包。SDM 虚拟币模式同样依次使用公款、收银机个人余额和 SDM 钱包余额；前两者不足时直接从 SDM 钱包扣款，无需先存入收银机。
- 在已绑定餐厅的收银机中，店主可进入「公款」查看分配比例、调整留存或将当前币种公款转回个人余额。公款默认 0%，单击加减按钮立即从店主份额调整 5 个百分点，店员分红不变。整笔转回个人余额仍需确认。个人钱箱不提供公款功能。
- 使用本体配置的货币。设置 `customCurrencyItem` 为 `minecraft:emerald` 时，一单位对应一颗普通绿宝石。开启 `sdmShopCurrencyCompat` 时优先使用 `sdmShopCurrencyKey` 指定的钱包，默认 `basic_money`。个人余额与公款均按币种分开保存，无自动兑换。
- 旧测试包不认识公款和升级数据，回退版本时请一并恢复升级前的存档备份。

### 好评点调试

使用与本体调试指令相同的 4 级权限。玩家先执行 `/ordertocook dev true` 开启开发模式，结束调试后可执行 `/ordertocook dev false` 关闭。

| 指令 | 用途 |
|---|---|
| `/otcplus points` | 查看最近打单机的餐厅编号、坐标和好评点 |
| `/otcplus points 100` | 增加 100 好评点 |
| `/otcplus points -50` | 减少 50 好评点，余额不足时整笔取消 |

以玩家脚下方块为中心，在当前维度已加载的区块内，X、Z 各 ±64 格，Y ±8 格，按三维直线距离选取最近打单机。同距离时按 X、Z、Y 从小到大选择。只改变可消费的好评点，保留星级、近期订单、累计好评和升级等级。

### 顾客满意度与评价

- 打开打单机可查看餐厅星级、近期评价数、累计好评和好评点。无需放置收银机。外卖沿用原有配送规则。
- 顾客头顶显示满意度。浅色刻度表示四星门槛，金色刻度表示五星门槛。两者随顾客到店时的熟客关系等级移动。准星对准顾客可看百分比和剩余时间，最后 60 秒显示沙漏和倒计时，边框轻微闪动。客户端输入 `/otcplus bars` 切换头顶显示。
- 打单机堂食从顾客实际出现时开始计算。接单不会重置订单期限。散客从到店开始等待，接待前每分钟消耗 10 点满意度，接待时保留此前的等待损失。
- 备餐阶段按全单食物总份数计算。前 45 秒加每份 20 秒合计消耗 20 点满意度，这段时间最多占完整时限的 80%。送到时锁定评分，顾客用餐不扣时间。用餐结束后像素星星在原满意度条中心显示 3 秒，随距离缩小，最后 0.75 秒淡出。默认满意度达到 80、60、35 分分别对应五星、四星、三星，其余按时送达为两星。22 份及以上的加急单按时送达至少四星。提前收盘再扣一星，最低一星。
- 标准模式下，散客无人接待直至离店给三星，接待后超时给两星。打单机堂食订单超时时，根据到期一刻的满意度和该顾客的四星门槛判定。四星及以上不记录、不显示星级，低于四星按实际三星或两星记录并显示。大份加急单的四星保底仅限成功送餐。超时不增加累计好评和好评点。未接取的候选单和未生成顾客的机器单不计入评价。
- 最近 30 条评价决定星级，开业时以 3 条三星作为初始权重，窗口满后全部由真实评价决定。四、五星各计一次累计好评。成功交付的三至五星分别获得 1、2、3 点。数据按维度和打单机编号独立存档。
- 兼容女仆餐厅营业中和村民顾客的接待、交付与离店流程。客户端和服务端请使用同一版本。

### 复古收银机

- 标题优先显示打单机的店名，未命名时显示「餐厅 #编号」。悬停可查看完整店名与编号。
- 收银机采用 3×3 有序合成。首行中间放玻璃或玻璃板，其余两格留空。第二行从左到右放铁锭、红石粉、铁锭，第三行放木板、箱子、木板。木板可混用。
- 放在实心方块或柜台上。放置时自动绑定 5 格内最近的打单机，继承店主。每台打单机只能绑定一台收银机。若最近的打单机已有绑定，需先拆除原收银机，再右键新收银机。旧存档的同店多台收银机仅保留主机绑定，其余方块留在原处。首次绑定无法确认离线店主时，等店主上线后右键重试。周围无打单机时，首位右键者认领个人钱箱，同一维度同一玩家共用个人余额。
- 空手潜行右键打单机提交入店申请。店主在收银机「店员管理」审批。点击加减调整 1%，按住 Shift 调整 5%，剩余份额归店主。0% 仍是店员，移除后保留旧余额。
- 黄铜金额窗显示上一单分账前合计，数字随宽度缩放。胡桃木界面的小票列出餐费、顾客小费和女仆小费。未安装女仆餐厅营业中时只显示餐费和顾客小费。顾客小费已包含在下单了的结算金额中。女仆餐厅营业中 0.3.8 的好感度奖励按分红比例入账，同一订单号和币种的奖励合并到上一单。个人存取不改金额窗。收银机不再重复播报收益。
- 订单收入和额外奖励按比例记入个人账户及已启用的公款。奖励不重复计入单数。每种货币分别记账，零头保留。背包全部存入会扫描快捷栏和主背包共 36 格，存入当前币种的普通货币。自定义名称或特殊数据的物品不自动存入。
- 单击面额按钮取一枚，Shift + 单击最多取一组，优先合并已有堆叠，再填空格。全部取出仍按大面额优先。背包不足只扣实际放入的数量。SDM 模式下面额按钮同样显示，但不会发 oTc 币：单击从收银机余额领取等额到 SDM 钱包，Shift + 单击最多领 64 枚；钱包全额存入及取出按钱包实际变动记账。
- 拆除收银机保留账本，未绑定时由下单了原样发放。切回原币种可取旧余额。

### 旧版升级

先备份存档。客户端和服务端都只保留一个新版 OtcPlus，移出旧 OtcPlus 和独立收银机。合并版使用 otcplus:cash_register，为旧注册名提供 Forge 缺失映射，继续读取各维度原有的 order_cash_register.dat。请先在存档副本中核对方块、绑定和余额。

详见 [双版本检查记录](docs/forge-0.2.0-review.md)。

铭牌登记的座位按实测椅面高度修正坐姿，同时保留本体给女仆顾客的 9/16 格抬升。

### Sable / 机械动力：航空学

餐厅开在物理结构上时：

- 顾客座椅留在结构的 plot 坐标系内，由 Sable 负责投影与跟随，**不做任何手动位移**
  （这一条很关键：把座椅改写进世界坐标会让它逐帧抖动）
- 收银机按玩家与方块中心的实时世界距离检查交互范围。距离达到 8 格时界面自动关闭。
- 顾客名字隐藏时，满意度条和评分仍可通过独立的场景绘制路径显示。服务端按世界位置判断同步距离，客户端按 Sable 插值后的结构姿态定位。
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
