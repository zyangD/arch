
# 开发规范指南（arch-manager 项目）

> 适用于 `arch-manager` 项目。基于项目实际技术栈和结构定制，请严格遵循。

## 一、项目基本信息

- **工作目录**：`D:\project\arch-manager`
- **作者**：zhuozhuo
- **注释语言**：中文（第一语言）
- **构建工具**：Maven
- **项目结构**：多模块聚合工程（父工程 + 子模块）

## 二、技术栈与版本要求

| 技术/依赖                     | 版本/说明                                  |
|------------------------------|-------------------------------------------|
| JDK                          | 1.8 （`java.version` 1.8）                |
| Spring Boot                  | 2.3.12.RELEASE                            |
| 核心依赖                     | `spring-boot-starter-web`                 |
| 打包方式                     | 父工程 `pom`，子模块 `arch-start` 为 `war` |
| Web 容器                     | 内置 Tomcat（provided scope，可能外置部署）|
| 测试框架                     | `spring-boot-starter-test`（test scope）  |

## 三、目录结构规范

当前项目目录结构如下，请保持或按此扩展：

```
arch-manager
└── arch-start
    └── src
        ├── main
        │   ├── java
        │   │   └── com
        │   │       └── arch
        │   │           └── nancheng      # 业务代码根包
        │   └── resources
        │       ├── static                    # 静态资源
        │       └── templates                 # 模板文件
        └── test
            └── java
                └── com
                    └── arch
                        └── nancheng      # 测试代码根包
```

**约束**：
- 所有 Java 类必须放在 `com.arch.nancheng` 包（或子包）下。
- 子模块新增模块时，需在父工程 `pom.xml` 的 `<modules>` 中声明。

## 四、分层架构规范

| 层级          | 职责说明                         | 开发约束与注意事项                                           |
|---------------|----------------------------------|--------------------------------------------------------------|
| **Controller**| 处理 HTTP 请求与响应，定义 API 接口 | 不直接访问数据库，必须通过 Service 层调用                    |
| **Service**   | 实现业务逻辑、事务管理与数据校验   | 必须通过 Repository 层访问数据库；返回 DTO 而非 Entity（除非必要） |
| **Repository**| 数据库访问与持久化操作             | 继承 `JpaRepository`；使用 `@EntityGraph` 避免 N+1 查询问题   |
| **Entity**    | 映射数据库表结构                   | 不直接返回给前端（需转换为 DTO）；包名建议 `entity`           |

### 接口与实现分离

- 所有接口实现类需放在接口所在包下的 `impl` 子包中。
- 例如：`com.arch.nancheng.service.UserService` 对应实现 `com.arch.nancheng.service.impl.UserServiceImpl`。

## 五、安全与性能规范

### 输入校验

- 使用 `@Valid` 与 JSR-303 校验注解（如 `@NotBlank`, `@Size` 等）
  - **注意**：Spring Boot 2.x 中使用 `javax.validation.constraints.*`，**不是** `jakarta.validation.constraints.*`。
- 禁止手动拼接 SQL 字符串，防止 SQL 注入攻击。

### 事务管理

- `@Transactional` 注解仅用于 **Service 层**方法。
- 避免在循环中频繁提交事务，影响性能。

## 六、代码风格规范

### 命名规范

| 类型       | 命名方式         | 示例                  |
|------------|------------------|-----------------------|
| 类名       | UpperCamelCase   | `UserServiceImpl`     |
| 方法/变量  | lowerCamelCase   | `saveUser()`          |
| 常量       | UPPER_SNAKE_CASE | `MAX_LOGIN_ATTEMPTS`  |

### 注释规范

- 所有类、方法、字段需添加 **Javadoc** 注释，注释使用中文。
- 关键业务逻辑处添加行内注释（中文）。

### 类型命名规范（阿里巴巴风格）

| 后缀  | 用途说明         | 示例         |
|-------|------------------|--------------|
| DTO   | 数据传输对象     | `UserDTO`    |
| DO    | 数据库实体对象   | `UserDO`     |
| BO    | 业务逻辑封装对象 | `UserBO`     |
| VO    | 视图展示对象     | `UserVO`     |
| Query | 查询参数封装对象 | `UserQuery`  |

### 实体类简化工具

- 使用 Lombok 注解替代手动编写 getter/setter/构造方法：
  - `@Data`
  - `@NoArgsConstructor`
  - `@AllArgsConstructor`

> 注意：请确认项目已引入 Lombok 依赖及 IDE 插件支持。若未引入，则需手动编写相应方法。

## 七、扩展性与日志规范

### 接口优先原则

- 所有业务逻辑通过接口定义（如 `UserService`），具体实现放在 `impl` 包中（如 `UserServiceImpl`）。

### 日志记录

- 使用 `@Slf4j` 注解代替 `System.out.println`。
- 日志输出建议使用参数化方式，避免字符串拼接。

## 八、多模块工程特别约定

- **父工程 `arch-manager`**：
  - 统一管理依赖版本（`<dependencyManagement>` 或直接声明依赖，当前为直接声明）。
  - 不包含实际业务代码，仅负责模块聚合和公共配置。
- **子模块 `arch-start`**：
  - 作为启动模块（`war` 包），包含 Spring Boot 启动类和配置文件。
  - 启动类建议放在 `com.arch.nancheng` 包下，并添加 `@SpringBootApplication` 注解。
- 新增子模块时，需在父工程 `pom.xml` 中注册 `<module>`，并遵守统一包名前缀 `com.arch.nancheng`。

## 九、编码原则总结

| 原则      | 说明                                       |
|-----------|--------------------------------------------|
| **SOLID** | 高内聚、低耦合，增强可维护性与可扩展性     |
| **DRY**   | 避免重复代码，提高复用性                   |
| **KISS**  | 保持代码简洁易懂                           |
| **YAGNI** | 不实现当前不需要的功能                     |
| **OWASP** | 防范常见安全漏洞，如 SQL 注入、XSS 等      |

## 十、其他注意事项

- 由于 JDK 版本为 1.8，请勿使用 Java 9+ 特性（如 `var`、模块化等）。
- 资源文件统一放在 `src/main/resources` 下，静态资源放在 `static`，模板放在 `templates`。
- 测试类放在 `src/test/java` 对应包下，命名以 `Test` 结尾。
