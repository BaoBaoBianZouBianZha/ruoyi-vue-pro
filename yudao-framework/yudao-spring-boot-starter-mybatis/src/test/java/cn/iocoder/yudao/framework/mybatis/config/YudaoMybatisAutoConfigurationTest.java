package cn.iocoder.yudao.framework.mybatis.config;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.DatabaseIdProvider;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.AbstractDataSource;

import javax.sql.DataSource;
import java.io.InputStream;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link YudaoMybatisAutoConfiguration} databaseId support.
 */
class YudaoMybatisAutoConfigurationTest {

    private final YudaoMybatisAutoConfiguration configuration = new YudaoMybatisAutoConfiguration();

    @Test
    void testDatabaseIdProviderDetectsMysql() throws Exception {
        DatabaseIdProvider provider = configuration.databaseIdProvider();
        String databaseId = provider.getDatabaseId(mockDataSource("MySQL"));
        assertThat(databaseId).isEqualTo("mysql");

        Configuration mybatisConfig = new Configuration();
        mybatisConfig.setDatabaseId(databaseId);
        parseExampleMapper(mybatisConfig);

        MappedStatement statement = mybatisConfig.getMappedStatement(
                "cn.iocoder.yudao.framework.mybatis.config.DatabaseIdExampleMapper.selectNow");
        assertThat(statement.getBoundSql(null).getSql()).contains("DATE_FORMAT");
    }

    @Test
    void testDatabaseIdProviderDetectsOracle() throws Exception {
        DatabaseIdProvider provider = configuration.databaseIdProvider();
        String databaseId = provider.getDatabaseId(mockDataSource("Oracle"));
        assertThat(databaseId).isEqualTo("oracle");

        Configuration mybatisConfig = new Configuration();
        mybatisConfig.setDatabaseId(databaseId);
        parseExampleMapper(mybatisConfig);

        MappedStatement statement = mybatisConfig.getMappedStatement(
                "cn.iocoder.yudao.framework.mybatis.config.DatabaseIdExampleMapper.selectNow");
        assertThat(statement.getBoundSql(null).getSql()).contains("TO_CHAR");
    }

    @Test
    void testDatabaseIdProviderDetectsOracle12c() throws Exception {
        DatabaseIdProvider provider = configuration.databaseIdProvider();
        String databaseId = provider.getDatabaseId(mockDataSource("Oracle12c"));
        assertThat(databaseId).isEqualTo("oracle");
    }

    @Test
    void testDatabaseIdProviderDetectsMariaDb() throws Exception {
        DatabaseIdProvider provider = configuration.databaseIdProvider();
        String databaseId = provider.getDatabaseId(mockDataSource("MariaDB"));
        assertThat(databaseId).isEqualTo("mysql");
    }

    private void parseExampleMapper(Configuration configuration) throws Exception {
        try (InputStream inputStream = Resources.getResourceAsStream("mapper/DatabaseIdExampleMapper.xml")) {
            XMLMapperBuilder builder = new XMLMapperBuilder(inputStream, configuration,
                    "mapper/DatabaseIdExampleMapper.xml", configuration.getSqlFragments());
            builder.parse();
        }
    }

    private DataSource mockDataSource(String productName) {
        return new AbstractDataSource() {
            @Override
            public Connection getConnection() throws SQLException {
                return mockConnection(productName);
            }

            @Override
            public Connection getConnection(String username, String password) throws SQLException {
                return getConnection();
            }
        };
    }

    private Connection mockConnection(String productName) {
        InvocationHandler handler = new InvocationHandler() {
            @Override
            public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                String name = method.getName();
                switch (name) {
                    case "getMetaData":
                        return mockMetaData(productName);
                    case "close":
                        return null;
                    case "isClosed":
                        return false;
                    case "unwrap":
                        Class<?> iface = (Class<?>) args[0];
                        return iface.isInstance(proxy) ? proxy : null;
                    case "isWrapperFor":
                        Class<?> wrapper = (Class<?>) args[0];
                        return wrapper.isInstance(proxy);
                    case "toString":
                        return "MockConnection(" + productName + ")";
                    case "hashCode":
                        return System.identityHashCode(proxy);
                    case "equals":
                        return proxy == args[0];
                    default:
                        throw new UnsupportedOperationException("Unsupported Connection method: " + name);
                }
            }
        };
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class[]{Connection.class}, handler);
    }

    private DatabaseMetaData mockMetaData(String productName) {
        InvocationHandler handler = new InvocationHandler() {
            @Override
            public Object invoke(Object proxy, Method method, Object[] args) {
                String name = method.getName();
                switch (name) {
                    case "getDatabaseProductName":
                        return productName;
                    case "getDatabaseProductVersion":
                        return "1.0";
                    case "getURL":
                        return "jdbc:" + productName.toLowerCase();
                    case "unwrap":
                        Class<?> iface = (Class<?>) args[0];
                        return iface.isInstance(proxy) ? proxy : null;
                    case "isWrapperFor":
                        Class<?> wrapper = (Class<?>) args[0];
                        return wrapper.isInstance(proxy);
                    case "toString":
                        return "MockDatabaseMetaData(" + productName + ")";
                    case "hashCode":
                        return System.identityHashCode(proxy);
                    case "equals":
                        return proxy == args[0];
                    default:
                        throw new UnsupportedOperationException("Unsupported DatabaseMetaData method: " + name);
                }
            }
        };
        return (DatabaseMetaData) Proxy.newProxyInstance(DatabaseMetaData.class.getClassLoader(),
                new Class[]{DatabaseMetaData.class}, handler);
    }
}
