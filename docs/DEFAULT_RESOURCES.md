# 默认资源完整性验收

2026-11-17按用户要求检查源码、发行JAR和首次启动的默认配置，未发现StarRecipe遗漏资源，无需改动运行时释放逻辑。

- 19份默认YAML来自 `src/main/resources/`：3份根配置、1份统一语言、1份默认配方、14份GUI；`plugin.yml`仅用于描述插件，不释放到数据目录。
- 首次安装由现有Resources、语言/配方/菜单迁移加载器在storage worker完成，保留既有配置与版本校验；不能以复制默认配方覆盖管理员自定义配方目录。
- `recipes/generated.yml`、`unlocks.db`和历史迁移备份为运行时数据，不作为发行默认文件。CE素材和材料定义沿用项目独立资源目录，不从本插件JAR覆盖其他插件。
- 44项JUnit测试和Maven package通过，源码/JAR配置文件清单一致。Purpur26.3-2655/Java25独立进程首次启动核对19文件；追加中文注释与未知字段后第二次启动，19文件SHA256保持不变。
- 隔离服未安装CE，默认生成器配方在后续注册时因CE缺失停用插件；本轮验证默认资源完整释放与配置保留，不能据此宣称完整CE制作、客户端或Folia实测通过。

跨插件证据在 `D:/codex/AsterStats/target/default-resources-smoke/`；最终哈希、暂存和备份信息见本项目 `artifacts/default-resources-delivery.json`。未获正常重启授权，只暂存更新JAR，不热替换运行包或重载全服。
