# RogueKnight

Bài tập lớn được phát triển bỏi nhóm 2, lớp 172865, HUST-2026.1.

RogueKnight là game chiến thuật theo lượt trên PC, phát triển bằng Java và libGDX. Trò chơi lấy cảm hứng từ cờ vua và roguelike: người chơi điều khiển Knight trên bàn cờ 8 × 8, lựa chọn hành động và trang bị để đối đầu với các quân địch có cách di chuyển, tấn công và chu kỳ hành động khác nhau.

## Yêu cầu môi trường

- **JDK 21**: cài Eclipse Temurin JDK 21 hoặc JDK tương thích.
- **Git**: dùng để clone repository.
- Không cần cài Gradle riêng; dự án sử dụng Gradle Wrapper đi kèm.

Kiểm tra Java trong terminal:

```bash
java -version
javac -version
```

## Tải mã nguồn

```bash
git clone https://github.com/do-manh-hiep/RogueKnight.git
cd RogueKnight
```

Các lệnh Gradle dưới đây cần được chạy tại thư mục gốc repository.

## Chạy game bằng terminal

Gradle Wrapper sẽ tự tải Gradle và các dependency cần thiết trong lần chạy đầu tiên.

**Windows PowerShell:**

```powershell
.\gradlew.bat :lwjgl3:run
```

**macOS / Linux:**

```bash
./gradlew :lwjgl3:run
```

Lệnh trên khởi chạy phiên bản Desktop của RogueKnight trực tiếp từ project, không cần tạo JAR trước.

## Tạo và chạy file JAR

Nếu muốn chạy game thông qua file `.jar`, cần build JAR trước.

### 1. Tạo JAR

Chạy tại thư mục gốc repository:

**Windows PowerShell:**

```powershell
.\gradlew.bat :lwjgl3:jar
```

**macOS / Linux:**

```bash
./gradlew :lwjgl3:jar
```

Sau khi build thành công, JAR được tạo trong:

```text
lwjgl3/build/libs/
```

Tên file có dạng `RogueKnight-<version>.jar`, trong đó `<version>` được lấy từ cấu hình phiên bản của project.

### 2. Chạy JAR

Dùng `java -jar` với đúng tên file vừa được tạo. Ví dụ:

**Windows PowerShell:**

```powershell
java -jar .\lwjgl3\build\libs\RogueKnight-<version>.jar
```

**macOS / Linux:**

```bash
java -jar ./lwjgl3/build/libs/RogueKnight-<version>.jar
```

Thay `<version>` bằng phần phiên bản trong tên JAR thực tế. Nên chạy lệnh từ thư mục gốc repository và giữ cấu trúc project để game truy cập được tài nguyên.

## Cấu trúc project

```text
RogueKnight/
├── logic/       # Trạng thái, luật chơi, AI và dữ liệu gameplay
├── core/        # Giao diện, input, render và hoạt ảnh
├── lwjgl3/      # Launcher và cấu hình ứng dụng Desktop
├── assets/      # Hình ảnh, âm thanh, font và tài nguyên
├── gradle/      # Gradle Wrapper
├── gradlew
├── gradlew.bat
├── settings.gradle
├── build.gradle
└── README.md
```

## Tài liệu dành cho người phát triển

Các hướng dẫn về cấu trúc hệ thống, thiết lập IDE, build/test, quy trình Git, conventions và debugging được chuyển sang [DEVELOPMENT.md](DEVELOPMENT.md).
