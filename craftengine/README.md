# 自定义工作台皮肤（1.3.0）

## 当前资源包

安装 `starrecipe-suite/` 到 `plugins/CraftEngine/resources/`。同一个包维护图鉴、详情和工作台，图片配置分为 `configuration/images.yml` 与 `configuration/workbench-images.yml`。工作台的 v2、v3 图片 ID、字体与字形沿用原配置。

从旧版升级时，先将 `starrecipe-crafting/` 备份到 `resources/` 外，再安装合并包，避免重复注册工作台图片。正常重启后沿用本服 CraftEngine 工作流构建及分发资源包。

以下为历史第一版候选说明，不属于本次部署；旧背景包含背包区域，不应启用。

## 第一版历史候选

这是原创像素绘制稿，非 AI 生图；预览图是布局合成，非游戏客户端截图。

## 导入与启用

1. 将 `starrecipe-workbench` 整个目录复制到服务端的 `plugins/CraftEngine/resources/`。
2. 正常重启，或按当前 CraftEngine 运维方式重新加载资源并执行资源包构建。26.9.2 隔离服已验证 `ce workflow default` 生成并校验成功；正式服应沿用其既有工作流。
3. 确认玩家收到并接受新资源包后，将 `plugins/StarRecipe/workbench-skin.yml` 的 `enabled` 改为 `true`，正常重启 StarRecipe 所在服务器。

未启用时维持原菜单；启用后仅对 `hasResourcePack()` 为真的玩家使用图片标题。该 Bukkit 状态只说明玩家接受过资源包，不能证明接受的是本次版本；管理员必须确认实际分发内容包含 `starrecipe:gui` 和 `starrecipe:space`，否则可能出现缺字。当前背景仅适用于默认 Shape 的列表6行、详情5行，改过槽位布局时请重新制作对应背景。

## 文件与坐标

- `list-v1.png`：176×222，6行菜单加玩家背包。
- `detail-v1.png`：176×204，5行菜单加玩家背包。
- 每格图标16×16，格距18，菜单首格图标原点(8,18)。
- 玩家背包首格原点(8, rows×18+32)，快捷栏位于背包原点下58像素。
- 字体 `ascent: 13`，标题先前移8像素；图像advance为177，绘制后回退169恢复原标题坐标。
- 菜单皮肤仅隐藏玻璃装饰，物品、按钮、数量、悬停说明仍由原插件实时渲染。
- 贴图无功能文字、物品或数量。预览上的标题与“背包”仅作位置示意。

## 已完成与边界

两张 RGBA 图已实际目视检查；坐标、尺寸、CE 生成字体 JSON 和资源包 ZIP 引用已检查。未完成真实客户端视觉验收，字体阴影、不同 GUI 缩放和其他客户端资源包冲突仍需游戏内检查。当前版本先提供预览，不自动启用或替换正式服的资源包。
