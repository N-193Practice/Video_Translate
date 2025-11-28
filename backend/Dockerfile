# マルチステージビルドを使用してイメージサイズを削減
# Java 25を使用

# ステージ1: ビルドステージ
# Java 25のMavenイメージが利用できない場合は、Eclipse Temurin 25 + Mavenを手動インストール
FROM eclipse-temurin:25-jdk AS build

# Mavenをインストール
ENV MAVEN_VERSION=3.9.11
ENV MAVEN_HOME=/usr/share/maven
ENV PATH=$MAVEN_HOME/bin:$PATH

RUN apt-get update && \
    apt-get install -y wget && \
    wget https://archive.apache.org/dist/maven/maven-3/${MAVEN_VERSION}/binaries/apache-maven-${MAVEN_VERSION}-bin.tar.gz && \
    tar -xzf apache-maven-${MAVEN_VERSION}-bin.tar.gz -C /usr/share && \
    mv /usr/share/apache-maven-${MAVEN_VERSION} $MAVEN_HOME && \
    rm apache-maven-${MAVEN_VERSION}-bin.tar.gz && \
    apt-get clean && \
    rm -rf /var/lib/apt/lists/*

WORKDIR /app

# Maven Wrapperとpom.xmlをコピー（backendディレクトリから）
COPY backend/.mvn/ .mvn
COPY backend/mvnw backend/pom.xml ./

# Maven Wrapperに実行権限を付与
RUN chmod +x ./mvnw

# 依存関係をダウンロード（キャッシュを活用）
RUN ./mvnw dependency:go-offline -B

# ソースコードをコピー（backendディレクトリから）
COPY backend/src ./src

# アプリケーションをビルド
RUN ./mvnw clean package -DskipTests -B

# ステージ2: ランタイムステージ
# AlpineではなくDebianベースのイメージを使用（glibcが必要なライブラリのため）
FROM eclipse-temurin:25-jre

WORKDIR /app

# ビルド済みJARファイルをコピー
COPY --from=build /app/target/*.jar app.jar

# ポートを公開
EXPOSE 8080

# FFmpegとヘルスチェック用のwgetをインストール
RUN apt-get update && \
    apt-get install -y ffmpeg wget && \
    apt-get clean && \
    rm -rf /var/lib/apt/lists/*

# ヘルスチェック
HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider http://localhost:8080/actuator/health || exit 1

# アプリケーションを起動
# JVMメモリ設定を最適化（Renderの無料プランは512MB RAM）
# -Xmx: 最大ヒープサイズ（システムメモリの約70%）
# -Xms: 初期ヒープサイズ
# -XX:+UseG1GC: G1ガベージコレクタを使用（メモリ効率が良い）
# -XX:MaxGCPauseMillis: GCの最大一時停止時間
ENTRYPOINT ["java", "-Xmx384m", "-Xms128m", "-XX:+UseG1GC", "-XX:MaxGCPauseMillis=200", "-jar", "app.jar"]

