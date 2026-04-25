# LLM Test

大语言模型（LLM）测试项目，包含 SafeTensors 模型文件解析和 Web 服务分析功能。

## 技术栈

- **Java** - 开发语言
- **SafeTensors** - 模型文件格式解析
- **Javalin/SimpleWebServer** - Web 服务器

## 项目结构

```
src/main/java/
├── AnalysisWebServer.java     # 分析 Web 服务器
├── ModelAnalyzer.java         # 模型分析器
├── RealModelAnalyzer.java     # 实际模型分析器
├── SafeTensorsReader.java     # SafeTensors 文件读取器
├── SimpleWebServer.java       # 简单 Web 服务器
└── TestDataGenerator.java     # 测试数据生成器
```

## 功能

### SafeTensorsReader

解析 `.safetensors` 格式的模型文件，读取：
- 模型张量信息
- 模型元数据
- 权重参数

### Web 服务器

提供模型分析结果的 Web 接口，支持：
- 模型结构查看
- 张量维度分析
- 参数统计

## 注意

- 模型文件（`.safetensors`）体积较大，未包含在仓库中
- 需要自行下载模型文件到项目目录

## 快速开始

```bash
# 编译项目
mvn compile

# 运行 Web 服务器
mvn exec:java -Dexec.mainClass="AnalysisWebServer"
```

访问 `http://localhost:7000` 查看分析结果。

## 作者

@trtkk
