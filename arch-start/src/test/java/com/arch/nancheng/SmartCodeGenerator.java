package com.arch.nancheng;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * 动态读取 properties 配置生成 Mapper 和 Domain 实体类
 */
public class SmartCodeGenerator {

    // ================== 项目路径配置 ==================
    // 替换为你项目的实际绝对路径或相对路径
    private static final String PROJECT_PATH = System.getProperty("D:\\project\\arch-center");
    private static final String DAO_MODULE_PATH = PROJECT_PATH + "/arch-dao/src/main/java";
    private static final String DOMAIN_MODULE_PATH = PROJECT_PATH + "/arch-domain/src/main/java";

    // 替换为你项目的基包名
    private static final String BASE_PACKAGE = "com.arch.nancheng";
    private static final String MAPPER_PACKAGE = BASE_PACKAGE + ".dao.mapper";
    private static final String ENTITY_PACKAGE = BASE_PACKAGE + ".domain.entity";

    // 需要忽略的表名
    private static final String IGNORE_TABLE = "tachinfo";

    public static void main(String[] args) {
        // 1. 读取配置文件
        Properties props = loadProperties("../src/main/resources/application-test.properties"); // 修改为你的配置文件路径

        String url = props.getProperty("spring.datasource.url");
        String username = props.getProperty("spring.datasource.username");
        String password = props.getProperty("spring.datasource.password");
        String driverClassName = props.getProperty("spring.datasource.driver-class-name", "com.mysql.cj.jdbc.Driver");

        if (url == null || username == null) {
            throw new RuntimeException("配置文件中未找到完整的数据源配置！");
        }

        // 2. 连接数据库并生成代码
        try (Connection conn = DriverManager.getConnection(url, username, password)) {
            DatabaseMetaData metaData = conn.getMetaData();
            String catalog = conn.getCatalog();

            // 获取所有表
            ResultSet tables = metaData.getTables(catalog, null, "%", new String[]{"TABLE"});

            while (tables.next()) {
                String tableName = tables.getString("TABLE_NAME");

                // 忽略 tachinfo 表
                if (IGNORE_TABLE.equalsIgnoreCase(tableName)) {
                    System.out.println("忽略表: " + tableName);
                    continue;
                }

                System.out.println("正在处理表: " + tableName);

                // 获取表字段
                ResultSet columns = metaData.getColumns(catalog, null, tableName, null);
                List<FieldInfo> fieldList = new ArrayList<>();
                while (columns.next()) {
                    FieldInfo field = new FieldInfo();
                    field.setColumnName(columns.getString("COLUMN_NAME"));
                    field.setColumnType(columns.getString("TYPE_NAME"));
                    field.setRemarks(columns.getString("REMARKS"));
                    fieldList.add(field);
                }

                // 生成实体类
                generateEntity(tableName, fieldList);
                // 生成Mapper接口
                generateMapper(tableName);
            }
            System.out.println("代码生成完毕！");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * 读取 Properties 文件
     */
    private static Properties loadProperties(String filePath) {
        Properties props = new Properties();
        try (FileInputStream fis = new FileInputStream(filePath)) {
            props.load(fis);
        } catch (IOException e) {
            throw new RuntimeException("读取配置文件失败: " + filePath, e);
        }
        return props;
    }

    /**
     * 生成 Mapper 接口
     */
    private static void generateMapper(String tableName) throws IOException {
        String entityName = toCamelCase(tableName, true);
        String mapperName = entityName + "Mapper";

        String packagePath = MAPPER_PACKAGE.replace(".", "/");
        File dir = new File(DAO_MODULE_PATH, packagePath);
        if (!dir.exists()) dir.mkdirs();

        File file = new File(dir, mapperName + ".java");
        try (FileWriter fw = new FileWriter(file)) {
            fw.write("package " + MAPPER_PACKAGE + ";\n\n");
            fw.write("import " + ENTITY_PACKAGE + "." + entityName + ";\n");
            fw.write("import org.apache.ibatis.annotations.Mapper;\n\n");
            fw.write("@Mapper\n");
            fw.write("public interface " + mapperName + " {\n\n");
            fw.write("}\n");
        }
    }

    /**
     * 生成 Domain 实体类
     */
    private static void generateEntity(String tableName, List<FieldInfo> fieldList) throws IOException {
        String entityName = toCamelCase(tableName, true);

        String packagePath = ENTITY_PACKAGE.replace(".", "/");
        File dir = new File(DOMAIN_MODULE_PATH, packagePath);
        if (!dir.exists()) dir.mkdirs();

        File file = new File(dir, entityName + ".java");
        try (FileWriter fw = new FileWriter(file)) {
            fw.write("package " + ENTITY_PACKAGE + ";\n\n");
            fw.write("import lombok.Data;\n");
            fw.write("import java.io.Serializable;\n\n");
            fw.write("@Data\n");
            fw.write("public class " + entityName + " implements Serializable {\n\n");
            fw.write("    private static final long serialVersionUID = 1L;\n\n");

            for (FieldInfo field : fieldList) {
                String fieldName = toCamelCase(field.getColumnName(), false);
                String javaType = mapJavaType(field.getColumnType());

                // 生成注释
                if (field.getRemarks() != null && !field.getRemarks().trim().isEmpty()) {
                    fw.write("    /** " + field.getRemarks().trim() + " */\n");
                }
                fw.write("    private " + javaType + " " + fieldName + ";\n\n");
            }

            fw.write("}\n");
        }
    }

    // ================== 工具方法 ==================

    /**
     * 下划线转驼峰
     */
    private static String toCamelCase(String underscoreName, boolean capitalizeFirstLetter) {
        StringBuilder result = new StringBuilder();
        boolean nextUpper = capitalizeFirstLetter;

        for (char c : underscoreName.toCharArray()) {
            if (c == '_') {
                nextUpper = true;
            } else {
                result.append(nextUpper ? Character.toUpperCase(c) : Character.toLowerCase(c));
                nextUpper = false;
            }
        }
        return result.toString();
    }

    /**
     * 数据库类型映射到 Java 类型
     */
    private static String mapJavaType(String dbType) {
        if (dbType == null) return "String";
        switch (dbType.toUpperCase()) {
            case "BIGINT": return "Long";
            case "INT": case "INTEGER": case "TINYINT": case "SMALLINT": return "Integer";
            case "FLOAT": case "REAL": return "Float";
            case "DOUBLE": return "Double";
            case "DECIMAL": case "NUMERIC": return "java.math.BigDecimal";
            case "DATE": return "java.time.LocalDate";
            case "TIME": return "java.time.LocalTime";
            case "DATETIME": case "TIMESTAMP": return "java.time.LocalDateTime";
            case "BIT": case "BOOLEAN": return "Boolean";
            case "BLOB": case "LONGBLOB": return "byte[]";
            default: return "String";
        }
    }

    /**
     * 字段信息内部类
     */
    private static class FieldInfo {
        private String columnName;
        private String columnType;
        private String remarks;

        public String getColumnName() { return columnName; }
        public void setColumnName(String columnName) { this.columnName = columnName; }
        public String getColumnType() { return columnType; }
        public void setColumnType(String columnType) { this.columnType = columnType; }
        public String getRemarks() { return remarks; }
        public void setRemarks(String remarks) { this.remarks = remarks; }
    }
}
