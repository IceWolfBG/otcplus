# Order To Cook: Plus

Unofficial community extension for **Order To Cook** (下单了).
Not affiliated with, sponsored by, or endorsed by the original author.

---

## What it does

Order To Cook only seats customers on its own chair block. This mod lets the restaurant use
**chairs, stools, benches and sofas from other mods** as seats — without touching the blocks
themselves. No model swapping, no replaced collision, no free blocks.

## 中文说明

《下单了》的顾客只认它自己的椅子。本模组让餐厅可以直接使用**其他模组的椅子、凳子、长椅、沙发**
作为座位，并且不改动方块本身——不替换模型、不替换碰撞、也不会凭空产岀别的模组的方块。

### 用法

1. **1 把《下单了》椅子 + 1 个名牌** 无序合成「**座位铭牌**」（创造模式在《下单了》标签页）
2. 手持铭牌**右键**其他模组的椅子 → 登记为餐厅座位
3. **再次右键** → 每次旋转 90°，屏幕中下方提示当前朝向
4. **潜行 + 右键** → 取消登记
5. 空手右键椅子仍然是坐下，原行为不变

判定范围按方块 ID 匹配：`chair` / `stool` / `bench` / `seat` / `sofa` / `couch` / `settee`。
手持铭牌点击任何方块都不会触发方块自身的交互，只会在不可登记时给出提示。

### 支持版本

| Minecraft | Loader | Jar |
|---|---|---|
| 1.20.1 | Forge | `otcplus-1.20.1-forge-<version>.jar` |
| 1.21.1 | NeoForge | `otcplus-1.21.1-neoforge-<version>.jar` |

两个版本功能一致，代码按 loader 各自维护在 `forge-1.20.1/` 与 `neoforge-1.21.1/`。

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

GPL-3.0. See [LICENSE](LICENSE).
