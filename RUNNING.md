# 餐厅管理系统运行说明

## 当前打包结果

已将 Vue 前端打包并复制到 Spring Boot 静态资源目录，最终生成单个后端 Jar：

```text
target/demo-0.0.1-SNAPSHOT.jar
```

运行这个 Jar 后，浏览器直接访问后端端口即可打开系统：

```text
http://127.0.0.1:8080
```

## 当前开发环境版本

本机当前成功构建使用的版本：

```text
JDK: 24.0.2
Node.js: v24.15.0
npm: 11.12.1
Maven Wrapper: Apache Maven 3.9.15
Spring Boot: 4.0.6
Vue: 3.5.34
Vite: 8.0.14
```

最低建议环境：

```text
JDK 17 或更高
Node.js 20 或更高
npm 10 或更高
```

## 数据库

项目使用本地 H2 文件数据库，不需要安装 MySQL。

数据库配置在：

```text
src/main/resources/application.properties
```

数据库文件会自动生成在运行目录：

```text
data/restaurant.mv.db
data/restaurant.lock.db
```

如果删除或不复制 `data/`，程序会自动生成新数据库，并初始化基础桌位和菜品。

如果要保留营业记录、订单、会员、账号等数据，需要一起复制 `data/` 文件夹。

## 一键运行已打包 Jar

在项目根目录执行：

```powershell
cd F:\demo
$env:JAVA_HOME='C:\Program Files\Java\jdk-24'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
java -jar target\demo-0.0.1-SNAPSHOT.jar
```

然后打开：

```text
http://127.0.0.1:8080
```

## 从源码重新打包

### 1. 打包前端

```powershell
cd F:\demo\frontend
npm install
npm run build
```

### 2. 复制前端到后端静态目录

```powershell
$static = 'F:\demo\src\main\resources\static'
if (Test-Path $static) { Remove-Item -LiteralPath $static -Recurse -Force }
New-Item -ItemType Directory -Force $static | Out-Null
Copy-Item -Path 'F:\demo\frontend\dist\*' -Destination $static -Recurse -Force
```

### 3. 打包后端 Jar

```powershell
cd F:\demo
$env:JAVA_HOME='C:\Program Files\Java\jdk-24'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
.\mvnw.cmd -s .mvn\local-settings.xml clean package
```

生成：

```text
target/demo-0.0.1-SNAPSHOT.jar
```

## 开发模式运行

后端：

```powershell
cd F:\demo
$env:JAVA_HOME='C:\Program Files\Java\jdk-24'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
.\mvnw.cmd -s .mvn\local-settings.xml spring-boot:run
```

前端：

```powershell
cd F:\demo\frontend
npm install
npm run dev -- --host 0.0.0.0
```

开发模式访问：

```text
http://127.0.0.1:5173
```

## 默认测试账号

当前本机数据库里有测试账号：

```text
账号：admin
密码：123456
```

注意：这个账号存在于本机 `data/` 数据库中。如果换电脑不复制 `data/`，需要重新注册账号。

## 常见问题

### 运行后马上退出

确认你运行的是：

```powershell
java -jar target\demo-0.0.1-SNAPSHOT.jar
```

不要用 `npm run build` 或 `mvn test` 当作启动命令，它们执行完会正常退出。

### 8080 端口被占用

查看占用：

```powershell
Get-NetTCPConnection -LocalPort 8080 -State Listen
```

结束占用进程：

```powershell
Stop-Process -Id 进程ID -Force
```

### IDEA 运行失败

确认 IDEA 项目 SDK 使用的是：

```text
C:\Program Files\Java\jdk-24
```

不要使用 Java 8。
