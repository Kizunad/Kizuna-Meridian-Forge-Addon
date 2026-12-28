# 铸造

## 天材
随野外的产地出现，采一处少一处，不能合成，也不能再种。

| 名字 | ID | 采法 |
|---|---|---|
| 陨铁矿 | `meteoric_iron_ore` | 钻石镐以上，比黑曜石略快；掉一块陨铁，时运和精准采集都一样；微微发光 |
| 陨铁 | `meteoric_iron` | 陨铁矿掉的料，不怕岩浆 |
| 建木原木、建木，和去皮的两种 | `jianmu_log`、`jianmu_wood`、`stripped_…` | 斧；比寻常木头慢一倍，不着火 |
| 建木老皮 | `jianmu_old_bark` | 树身，六面都是树皮；比原木难砍，什么也不掉 |
| 建木木板、台阶、楼梯 | `jianmu_planks`、`jianmu_slab`、`jianmu_stairs` | 建木合成 |
| 建木叶 | `jianmu_leaves` | 剪刀或精准采集；从不枯落 |
| 建木心 | `jianmu_heart` | 斧，很慢；一棵只有一块，发光 |
| 雷击木 | `lightning_log` | 斧；已经烧焦，岩浆点不着；采了不再长 |
| 龙骨岩、龙骨 | `dragon_bone_block`、`dragon_bone` | 铁镐以上，比黑曜石好挖，掉龙骨；采了不再长 |
| 灵泉、灵泉水 | `spirit_spring`、`spirit_spring_water` | 拿空瓶舀，一口泉只有几份，舀走的慢慢回来；泉眼挖不走、炸不掉 |
| 灵芝丛、灵芝 | `lingzhi_plant`、`lingzhi` | 长在朽木上，空手就能采，底下的木头没了它就掉；采下的种不回去 |

方块 ID 前面都是 `meridian_forge:`。

## 兵器从哪来
- **买**：驿站和镇上铁匠铺的货架每天换一批，从哨棒、铁剑、猎弓这些粗货，到铁匠打的刀枪斧钺，再到镔铁棍、镔铁大枪、八角大锤，都可能摆出来，木石兵器每天至多两样；袖箭用的短箭驿站有。
- **定打**：在驿站铁匠那里交料、付工钱，到日子来取。铁匠货、镔铁棍、镔铁大枪、八角大锤、崖寺锡杖都接，也接锁子甲、札甲；山文甲要用陨铁。
- **打赢了拿**：官造和门派的兵器在路上动手的人手里，打倒他们有时会掉下来，多半用旧了。
- **自己做**：镖师、皮甲、棉甲、藤甲四套在工作台上缝，拿到主料就进配方书。
- **神兵**只在高级 Boss 手里和遗迹里，铁匠不卖也不打。

## 够得着多远
- 够多远跟着兵器的真长度走：`arms/<id>.json` 的 `length` 是握点到尖，照手持模型量。棍握在中段，出手时把往后滑，至少算全长的八成。
- 左键 = 空手 3 格 + 0.8 × 长度。寻常货大致是：匕首 3.5，剑、刀 3.9，棍 4.25，枪矛 4.5。枪矛贴身打不着（从眼前 2 格起才算，同原版矛），别的贴身也打得着。
- NPC 平砍从原版怪物空手的约 1.1 格（脚下中心量起）加同样的一截：剑约 2.0，枪约 2.7。
- 招式 = 目录里的出手距离 + 长度，玩家和 NPC 一样远，读 `meridian_weapon_length/arms.json`，两处要一致。
- 新加一件兵器：`length` 和模型差 3 厘米以上，单测就报错，并写出该填多少。软鞭、三节棍这类收在手里、甩开更长的写 `"unfolds": true`，长度要比模型长。

## 定打的登记
- 本仓只登记接哪些单、用什么料；下单、取货和记时间线都在城镇商人仓。
- 军中制式的甲写进标签 `meridian_forge:war_armour`（札甲、山文甲），商人仓照它多记一笔私造军甲。
- 缺陨铁时单子照样挂着，铁匠会说这料没处寻（标签 `meridian_merchants:smith/scarce`）。

定打的用料、工钱、工期在 `data/meridian_forge/smith_order/`；货架上的货在 `data/meridian_merchants/tags/item/wares/weapons/`，路上人手里的在 `data/meridian_passersby/tags/item/arms/`，数据包可以改。
给 NPC 配兵器时留意：镔铁大枪、崖寺锡杖模型各 127 块，只给有名有姓的人和头领，同屏别超过三四把；成群的兵和普通僧人不发。

## 穿在手脚上的兵器
穿在 BS3D 的手腕层、鞋层上，手空着，给空手招式加伤；普通左键空手也加。打一下磨一点，磨到头就碎。

| 名字 | ID | 用在 |
|---|---|---|
| 铁指虎、镔铁拳套 | `iron_knuckles`、`damask_gauntlets` | 拳 |
| 铜指套、点钢指套 | `copper_fingers`、`steel_fingers` | 指，略破甲 |
| 铁爪、虎爪 | `iron_claws`、`tiger_claws` | 爪，略破甲 |
| 铁头护腿靴、镔铁胫靴 | `iron_toe_boots`、`damask_greaves` | 腿；穿着照样护脚 |

加多少写在 `data/meridian_forge/worn_arms/`，规矩见人体附属的 Technique-Host 页。NPC 穿着也加，不磨；NPC 的原版普通近战不加。
在创造模式的战斗标签页里。生存里驿站铁匠有卖，每天摆哪几样不一定：铁和铜打的四件跟寻常兵器一档，点钢、镔铁的四件跟好兵器一档。

## 鞘
十只鞘，挂在 BS3D 的挂件层上，一只收一把。取和收的动作每只鞘各一段，剪辑在 PA，由快捷栏附属播。

| 名字 | ID | 收什么 | 挂在哪 |
|---|---|---|---|
| 铁箍皮鞘 | `dingda_scabbard` | 直刃的剑，环首厚背刀 | 左胯 |
| 坠星剑鞘、荧惑剑鞘、惊蛰剑鞘 | `falling_star_sheath`、`baleful_star_sheath`、`waking_thunder_sheath` | 剑 | 背后 |
| 霜信剑鞘 | `frost_letter_sheath` | 剑 | 左胯 |
| 潮骨刀鞘、流火刀鞘 | `tide_bone_sheath`、`flowing_ember_yi_sheath` | 弯刀 | 左胯 |
| 照水匕鞘 | `spring_mirror_sheath` | 匕首 | 后腰 |
| 寒戟刃套、暑戟刃套 | `cold_halberd_sheath`、`heat_halberd_sheath` | 只收自己那支 | 背后 |

- 清单在 `bs3d/forge/items.txtpb`。`draw_ticks` 等于拔剑剪辑全长；`stow_ticks` 等于收剑剪辑里 `release` 那一刻，不是全长。单测对着 PA 的剪辑核，PA 改了时长这里要一起改。
- 插着哪把画哪个柄，写在 `data/meridian_forge/sheaths/<id>.json`；表里没有的画寻常柄。和兵器登记表一样，开机时从 JAR 里读，`/reload` 不生效。
- 铁箍皮鞘在创造模式的战斗标签页里，神兵的鞘不放。眼下生存里都还拿不到。
