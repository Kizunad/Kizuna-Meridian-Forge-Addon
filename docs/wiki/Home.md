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
- **买**：驿站和镇上铁匠铺的货架每天换一批，从哨棒、铁剑、猎弓这些粗货，到铁匠打的刀枪斧钺，再到镔铁棍、八瓣双锤，都可能摆出来；袖箭用的短箭驿站有。
- **定打**：在驿站铁匠那里交料、付工钱，到日子来取。铁匠货、镔铁棍、八瓣双锤、双钩、鸳鸯钺、铁扇、绳镖、九节软鞭、三节棍、短拐都接，也接锁子甲、札甲；山文甲要用陨铁。
- **打赢了拿**：官造和门派的兵器在路上动手的人手里，打倒他们有时会掉下来，多半用旧了。
- **自己做**：镖师、皮甲、棉甲、藤甲四套在工作台上缝，拿到主料就进配方书。
- **神兵**只在高级 Boss 手里和遗迹里，铁匠不卖也不打。

## 定打记进时间线
- 每张定打单记一笔 `meridian_forge:smith_commissioned`：谁、在哪家铺子、打的什么、哪天下单、哪天能取。货架上买卖不记。
- 定的是军中制式的甲（标签 `meridian_forge:war_armour`：札甲、山文甲），另记一笔 `meridian_forge:war_armour_commissioned`，私造军甲。这笔算没人知道，只有接活的铁匠在场；眼下只记，没有后果。
- 缺陨铁时单子照样挂着，铁匠会说这料没处寻（标签 `meridian_merchants:smith/scarce`）。

定打的用料、工钱、工期在 `data/meridian_forge/smith_order/`；货架上的货在 `data/meridian_merchants/tags/item/wares/weapons/`，路上人手里的在 `data/meridian_passersby/tags/item/arms/`，数据包可以改。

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
