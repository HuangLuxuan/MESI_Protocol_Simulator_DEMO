# MESI 一致性协议 Cache 模拟器
## 项目概述
本项目是基于 MESI 协议（Invalid、Shared、Exclusive、Modified）的双核心 CPU Cache 一致性模拟器，用于直观展示多核环境下 Cache 行的状态变化、数据一致性维护逻辑及 LRU（最近最少使用）替换算法。通过读取预定义的内存访问轨迹文件（ `trace0.txt`/`trace1.txt`），模拟两个核心的读写操作，输出每一步时钟周期下 Cache 的状态转换、Miss/Hit 情况及数据同步过程，帮助理解多核 Cache 一致性的核心原理。
## 环境与依赖
* 运行环境：JDK 8 及以上版本
* 开发工具：支持 Java 的 IDE（如 IntelliJ IDEA、Eclipse）或 VS Code（配合 .vscode/settings.json 配置）
* 依赖库：无额外第三方依赖，纯 Java 原生实现
## 目录结构
``` plaintext
│  README.md               # 项目说明文档（本文档）
│  trace0.txt              # 核心0的内存访问轨迹文件（每行对应一个读写操作）
│  trace1.txt              # 核心1的内存访问轨迹文件（含NOP空操作）
│
├─.vscode
│      settings.json        # VS Code 编译、运行配置（指定JDK路径、输出目录等）
│
├─bin                      # 编译后字节码文件目录（执行程序的入口目录）
│  └─mesiSim               # 对应 `mesiSim` 包的字节码文件
│          Cache$CacheState.class  # Cache 内部状态枚举类（I/S/E/M）
│          Cache$Item.class        # Cache 行实体类（存储状态、Tag、组/路信息）
│          Cache.class             # Cache 核心逻辑类（MESI状态转换、LRU替换）
│          Core.class              # 核心调度类（读取轨迹文件、按周期返回操作）
│          MesiSim.class           # 程序入口类（初始化组件、调度双核心、输出日志）
│          Operation.class         # 操作解析类（解析轨迹文件中的读/写/NOP操作）
│
├─lib                      # 依赖库目录（本项目无额外依赖，预留扩展）
│
└─src                      # 源代码目录（可直接修改、编译的 Java 源码）
    └─mesiSim               # 对应 `mesiSim` 包的源代码
            Cache.java             # Cache 核心逻辑源码
            Core.java              # 核心调度源码
            MesiSim.java           # 程序入口源码
            Operation.java         # 操作解析源码
```
## 核心组件说明
1. 程序入口：`MesiSim.java`
    作为模拟器的控制中枢，负责：
   * 初始化 **core0**（绑定 `trace0.txt`）和 **core1**（绑定 `trace1.txt`）；
   * 初始化 **cache0** 和 **cache1**（配置：8 组、8 路、64 字节 Cache 行，索引分别为 0/1）；
   * 维护全局时钟周期（`clk`），按 “核心 0→核心 1” 的顺序轮流调度操作，省略了总线仲裁；
   * 触发本地操作（`onLocalRead`/`onLocalWrite`）和远程同步（`onRemoteRead`/`onRemoteWrite`），输出每一步的 Cache 状态变化。
1. 核心调度：`Core.java`
    负责读取并管理单个核心的内存访问轨迹：
   * 通过 `Scanner` 读取轨迹文件，将每行操作解析为 `Operation` 对象并存储；
   * 提供 `tick()` 方法：按时钟周期顺序返回当前操作（操作执行完后返回 NOP）；
   * 提供 `hlt()` 方法：判断当前核心的轨迹是否执行完毕（时钟周期 >= 操作总数）。
1. 操作解析：`Operation.java`
    解析轨迹文件中的每行操作，区分操作类型：
   * 正则匹配：通过 `^\\s*([01])\\s+([0-9A-Fa-f]{1,8})` 匹配 “读 / 写标记 + 十六进制地址”；
   * 操作类型：
     * `0`：读操作（`nRW = false`）；
     * `1`：写操作（`nRW = true`）；
     * 非匹配行（如 `NOP`）：空操作（`nop = true`）；
   * 提供 `toString()` 方法：格式化输出操作内容（如 `1 5000001c` 表示写地址 `5000001c`）。
1. Cache 核心逻辑：`Cache.java`
    实现 MESI 协议和 LRU 替换的核心逻辑，包含：
   * Cache 配置参数：`way`（路数）、`set`（组数）、`lineBytes`（Cache 行字节数）；
   * 内部类：
     * `Item`：Cache 行实体，存储状态（`state`）、Tag（`tag`）、组（`s`）、路（`w`）及仅用于 `findItem()` 函数返回值 LRU 替换标记；
     * `CacheState`：枚举类，定义 MESI 四种状态（`I`/`S`/`E`/`M`）；
   * 核心方法：
     * `findItem()`：根据地址查找 Cache 行，无命中时优先使用无效行，无无效行则触发 LRU 替换；
     * `onLocalRead()`/`onLocalWrite()`：处理本地核心的读 / 写操作，触发状态转换；
     * `onRemoteRead()`/`onRemoteWrite()`：处理其他核心的操作，同步当前 Cache 行状态（如远程写触发失效）；
     * `readLRU()`/`writeLRU()`/`isLRU()`：实现 LRU 替换算法，标记并查找最近最少使用的 Cache 行。
## 轨迹文件格式
`trace0.txt` 和 `trace1.txt` 采用 ASCII 文本格式，每行代表一个内存访问操作，格式规则如下：
   1. 有效操作：`[操作类型] [十六进制地址]`
      * 操作类型：0 表示读操作，1 表示写操作；
      * 地址：32 位十六进制数（如 40000000、5000001c），表示核心要访问的内存地址。
   2. 空操作：NOP
      * 表示当前核心在该时钟周期无内存访问操作，不触发 Cache 交互。
### 示例（`trace0.txt` 片段）：
``` plaintext
0 40000000  # 核心0：读地址 40000000
1 5000001c  # 核心0：写地址 5000001c
0 50000038  # 核心0：读地址 50000038
```
### 示例（`trace1.txt` 片段）：
``` plaintext
1 50000040  # 核心1：写地址 50000040
1 50000044  # 核心1：写地址 50000044
0 50000038  # 核心1：读地址 50000038
...
NOP         # 核心1：空操作
```
## 功能演示（带时钟周期输出）
模拟器按 “时钟周期” 逐步输出操作结果，每个核心执行一次操作对应一个时钟周期（核心 0→`tick N`，核心 1→`tick N+1`）。以下为关键功能场景的输出示例及说明：
1. 本地读写操作与状态转换
    **(1) 本地读：I → S（首次读未缓存地址，触发 Miss）**
    ``` plaintext
    ========
    tick 0: core0: 0 40000000
    Miss!!!!  # 未命中：Cache 行初始为 I（无效）状态
    Set 0, Way 0 is assigned to 40000000    
    Cache 0: Read 40000000 from bus  # 从总线加载数据到 Cache
    Cache 0: Set 0, Way 0 (40000000): I -> S  # 转为 S（共享）状态
    ```
    **(2) 本地写：I → E → M（首次写转 E，后续写转 M）**
    ``` plaintext
    # 首次写（I → E）
    ========
    tick 12: core0: 1 5000023c
    Miss!!!!
    Set 0, Way 2 is assigned to 50000200
    Cache 0: Read 50000200 from bus  # 加载数据
    Cache 0: Write 50000200 to memory  # 写通过（E状态要求与主存一致）
    Cache 0: Set 0, Way 2 (50000200): I -> E  # 转为 E（独占）状态

    # 后续写（E → M）
    ========
    tick 14: core0: 1 50000230
    Set 0, Way 2 is assigned to 50000200  # 已命中（E状态）
    Cache 0: Set 0, Way 2 (50000200): E -> M  # 转为 M（修改）状态（仅写 Cache，延迟同步内存）
    ```
1. 远程操作与一致性同步
    **(1) 远程写：E → I（其他核心写，当前核心 Cache 行失效）**
    ``` plaintext
    # 核心0先写，转为 E 状态
    ========
    tick 4: core0: 1 5000001c
    Miss!!!!
    Set 0, Way 1 is assigned to 50000000
    Cache 0: Read 50000000 from bus
    Cache 0: Write 50000000 to memory
    Cache 0: Set 0, Way 1 (50000000): I -> E

    # 核心1写同地址，触发核心0的 E → I
    ========
    tick 5: core1: 1 5000001c
    Miss!!!!
    Set 0, Way 1 is assigned to 50000000
    Cache 0: Set 0, Way 1 (50000000): E -> I  # 远程写触发失效
    Cache 1: Read 50000000 from bus
    Cache 1: Write 50000000 to memory
    Cache 1: Set 0, Way 1 (50000000): I -> E
    ```
    **(2) 远程读：M → S（其他核心读，当前核心 M 状态写回并转 S）**
    ``` plaintext
    # 核心1先写，转为 M 状态
    ========
    tick 13: core1: 1 50000044
    Set 1, Way 1 is assigned to 50000040
    Cache 1: Set 1, Way 1 (50000040): E -> M

    # 核心0读同地址，触发核心1的 M → S
    ========
    tick 32: core0: 0 50000044
    Miss!!!!
    Set 1, Way 1 is assigned to 50000040
    Cache 1: Write 50000040 to memory  # M状态写回内存（同步脏数据）
    Cache 1: Set 1, Way 1 (50000040): M -> S  # 转为 S 状态（共享）
    Cache 0: Read 50000040 from bus
    Cache 0: Set 1, Way 1 (50000040): I -> S
    ```
1. LRU 替换（M 状态行回收写回）
    当 Cache 组无无效行（I）时，替换最近最少使用的行；若替换行为 M 状态，需先写回内存以保证一致性：
    ``` plaintext
    ========
    tick 30: core0: 0 50001000
    Cache 0: Invalidating Cache Line: Set 0, Way 2: from 50000200(M) to 50001000  # LRU标记待替换行
    Miss!!!!
    Cache 0: Write 50000200 to memory  # M状态行写回内存（同步脏数据）
    Set 0, Way 2 is assigned to 50001000  # 替换为新地址
    Cache 0: Read 50001000 from bus
    Cache 0: Set 0, Way 2 (500001000): I -> S  # 新行转为 S 状态
    ```
## 完整运行输出
``` plaintext

========
tick 0: core0: 0 40000000
Miss!!!!
Set 0, Way 0 is assigned to 40000000    
Cache 0: Read 40000000 from bus
Cache 0: Set 0, Way 0 (40000000): I -> S

========
tick 1: core1: 0 40000000
Miss!!!!
Set 0, Way 0 is assigned to 40000000
Cache 1: Read 40000000 from bus
Cache 1: Set 0, Way 0 (40000000): I -> S

========
tick 2: core0: 0 40000040
Miss!!!!
Set 1, Way 0 is assigned to 40000040
Cache 0: Read 40000040 from bus
Cache 0: Set 1, Way 0 (40000040): I -> S

========
tick 3: core1: 0 40000040
Miss!!!!
Set 1, Way 0 is assigned to 40000040
Cache 1: Read 40000040 from bus
Cache 1: Set 1, Way 0 (40000040): I -> S

========
tick 4: core0: 1 5000001c
Miss!!!!
Set 0, Way 1 is assigned to 50000000
Cache 0: Read 50000000 from bus
Cache 0: Write 50000000 to memory
Cache 0: Set 0, Way 1 (50000000): I -> E

========
tick 5: core1: 1 5000001c
Miss!!!!
Set 0, Way 1 is assigned to 50000000
Cache 0: Set 0, Way 1 (50000000): E -> I
Cache 1: Read 50000000 from bus
Cache 1: Write 50000000 to memory
Cache 1: Set 0, Way 1 (50000000): I -> E

========
tick 6: core0: 0 50000038
Miss!!!!
Set 0, Way 1 is assigned to 50000000
Cache 1: Set 0, Way 1 (50000000): E -> S
Cache 0: Read 50000000 from bus
Cache 0: Set 0, Way 1 (50000000): I -> S

========
tick 7: core1: 0 50000038
Set 0, Way 1 is assigned to 50000000

========
tick 8: core0: 1 50000038
Set 0, Way 1 is assigned to 50000000
Cache 1: Set 0, Way 1 (50000000): S -> I
Cache 0: Write 50000000 to memory
Cache 0: Set 0, Way 1 (50000000): S -> E

========
tick 9: core1: 1 50000038
Miss!!!!
Set 0, Way 1 is assigned to 50000000
Cache 0: Set 0, Way 1 (50000000): E -> I
Cache 1: Read 50000000 from bus
Cache 1: Write 50000000 to memory
Cache 1: Set 0, Way 1 (50000000): I -> E

========
tick 10: core0: 0 50000020
Miss!!!!
Set 0, Way 1 is assigned to 50000000
Cache 1: Set 0, Way 1 (50000000): E -> S
Cache 0: Read 50000000 from bus
Cache 0: Set 0, Way 1 (50000000): I -> S

========
tick 11: core1: 1 50000040
Miss!!!!
Set 1, Way 1 is assigned to 50000040
Cache 1: Read 50000040 from bus
Cache 1: Write 50000040 to memory
Cache 1: Set 1, Way 1 (50000040): I -> E

========
tick 12: core0: 1 5000023c
Miss!!!!
Set 0, Way 2 is assigned to 50000200
Cache 0: Read 50000200 from bus
Cache 0: Write 50000200 to memory
Cache 0: Set 0, Way 2 (50000200): I -> E

========
tick 13: core1: 1 50000044
Set 1, Way 1 is assigned to 50000040
Cache 1: Set 1, Way 1 (50000040): E -> M

========
tick 14: core0: 1 50000230
Set 0, Way 2 is assigned to 50000200
Cache 0: Set 0, Way 2 (50000200): E -> M

========
tick 15: core1: 0 50000038
Set 0, Way 1 is assigned to 50000000

========
tick 16: core0: 0 50000420
Miss!!!!
Set 0, Way 3 is assigned to 50000400
Cache 0: Read 50000400 from bus
Cache 0: Set 0, Way 3 (50000400): I -> S

========
tick 17: core1: 1 5000008c
Miss!!!!
Set 2, Way 0 is assigned to 50000080
Cache 1: Read 50000080 from bus
Cache 1: Write 50000080 to memory
Cache 1: Set 2, Way 0 (50000080): I -> E

========
tick 18: core0: 0 5000060c
Miss!!!!
Set 0, Way 4 is assigned to 50000600
Cache 0: Read 50000600 from bus
Cache 0: Set 0, Way 4 (50000600): I -> S

========
tick 19: core1: 1 50000046
Set 1, Way 1 is assigned to 50000040

========
tick 20: core0: 0 5000082c
Miss!!!!
Set 0, Way 5 is assigned to 50000800
Cache 0: Read 50000800 from bus
Cache 0: Set 0, Way 5 (50000800): I -> S

========
tick 21: core1: NOP

========
tick 22: core0: 0 50000a3c
Miss!!!!
Set 0, Way 6 is assigned to 50000A00
Cache 0: Read 50000a00 from bus
Cache 0: Set 0, Way 6 (50000A00): I -> S

========
tick 23: core1: NOP

========
tick 24: core0: 0 50000c00
Miss!!!!
Set 0, Way 7 is assigned to 50000C00
Cache 0: Read 50000c00 from bus
Cache 0: Set 0, Way 7 (50000C00): I -> S

========
tick 25: core1: NOP

========
tick 26: core0: 0 50000e00
Cache 0: Invalidating Cache Line: Set 0, Way 0: from 40000000(S) to 50000E00
Miss!!!!
Set 0, Way 0 is assigned to 50000E00
Cache 0: Read 50000e00 from bus
Cache 0: Set 0, Way 0 (50000E00): I -> S

========
tick 27: core1: NOP

========
tick 28: core0: 1 50000020
Set 0, Way 1 is assigned to 50000000
Cache 1: Set 0, Way 1 (50000000): S -> I
Cache 0: Write 50000000 to memory
Cache 0: Set 0, Way 1 (50000000): S -> E

========
tick 29: core1: NOP

========
tick 30: core0: 0 50001000
Cache 0: Invalidating Cache Line: Set 0, Way 2: from 50000200(M) to 50001000
Miss!!!!
Cache 0: Write 50000200 to memory
Set 0, Way 2 is assigned to 50001000
Cache 0: Read 50001000 from bus
Cache 0: Set 0, Way 2 (50001000): I -> S

========
tick 31: core1: 1 50000020
Miss!!!!
Set 0, Way 1 is assigned to 50000000
Cache 0: Set 0, Way 1 (50000000): E -> I
Cache 1: Read 50000000 from bus
Cache 1: Write 50000000 to memory
Cache 1: Set 0, Way 1 (50000000): I -> E

========
tick 32: core0: 0 50000044
Miss!!!!
Set 1, Way 1 is assigned to 50000040
Cache 1: Write 50000040 to memory
Cache 1: Set 1, Way 1 (50000040): M -> S
Cache 0: Read 50000040 from bus
Cache 0: Set 1, Way 1 (50000040): I -> S

========
tick 33: core1: 1 50000010
Set 0, Way 1 is assigned to 50000000
Cache 1: Set 0, Way 1 (50000000): E -> M

========
tick 34: core0: 1 5000003c
Miss!!!!
Set 0, Way 1 is assigned to 50000000
Cache 1: Write 50000000 to memory
Cache 1: Set 0, Way 1 (50000000): M -> I
Cache 0: Read 50000000 from bus
Cache 0: Write 50000000 to memory
Cache 0: Set 0, Way 1 (50000000): I -> E

========
tick 35: core1: 0 50000030
Miss!!!!
Set 0, Way 1 is assigned to 50000000
Cache 0: Set 0, Way 1 (50000000): E -> S
Cache 1: Read 50000000 from bus
Cache 1: Set 0, Way 1 (50000000): I -> S
```
## 运行步骤
以下所有操作均在 工程根目录下执行，无需切换到子目录，通过命令手动指定源文件和输出目录：
1. 手动编译源代码
    使用 `javac` 命令编译 `src/mesiSim` 目录下的所有 Java 源码，并将编译后的字节码文件输出到 `bin` 目录（自动生成 `mesiSim` 包结构，与源码包对应）：
    ``` bash
    # 命令格式：javac -d 输出目录 源代码路径
    javac -d bin src/mesiSim/*.java
    ```
   * 说明：
      * `-d bin`：指定编译产物（.class 文件）的输出目录为根目录下的 `bin` 文件夹；
      * `src/mesiSim/*.java`：指定待编译的源代码路径（根目录下 `src/mesiSim` 文件夹中的所有 .java 文件）；
      * 执行成功后，`bin` 目录下会自动生成 `mesiSim` 子目录，并包含所有编译后的 .class 文件。
1. 手动运行程序
    使用 `java` 命令运行编译后的主类（`mesiSim.MesiSim`），通过 `-cp` 指定类路径（告诉 JVM 到 `bin` 目录查找 .class 文件）：
    ``` bash
    # 命令格式：java -cp 类路径 主类全限定名
    java -cp bin mesiSim.MesiSim
    ```
   * 说明：
      * `-cp bin`：设置类路径为根目录下的 `bin` 文件夹（JVM 会在 `bin` 中按包结构查找主类）；
      * `mesiSim.MesiSim`：主类的全限定名（`mesiSim` 包下的 `MesiSim` 类）；
      * 执行成功后，控制台会直接输出带时钟周期的运行日志，直至两个核心的轨迹文件均执行完毕。
1. （可选）保存运行日志
    若需保存控制台输出到日志文件（便于后续分析），可在运行命令后添加重定向符号，将输出写入根目录下的 `run.log` 文件：
    ``` bash
    java -cp bin mesiSim.MesiSim > run.log 2>&1
    ```
   * 说明：
     * `> run.log`：将标准输出（控制台打印的日志）写入 `run.log`；
     * `2>&1`：将错误输出（如异常信息）也重定向到 `run.log`，避免遗漏报错信息；
     * 日志文件会生成在工程根目录下，可直接用记事本或文本编辑器打开查看。
