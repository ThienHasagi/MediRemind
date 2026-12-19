# MediRemind

**Ứng dụng theo dõi lịch uống thuốc và quản lý đơn thuốc dành cho người cao tuổi và gia đình.**

# THÀNH VIÊN VÀ PHÂN CÔNG CÔNG VIỆC — NHÓM 7 (APP7)

| STT | Họ và tên | Mã sinh viên | Phần việc chung | Phần việc cá nhân | Đóng góp |
| :---: | --- | --- | --- | --- | :---: |
| **1** | **Hà Trường Thiện** | **B23DCVT404** | **Chủ trì kiến trúc tổng thể, thiết kế cơ sở dữ liệu, tích hợp các thành phần và hoàn thiện sản phẩm.** | **Toàn bộ module cốt lõi, ghép đôi và đồng bộ hai vai trò, quản lý thuốc, lịch lặp và báo thức, nhắc bằng tiếng Việt, CameraX và Gemini AI, đối chiếu hoạt chất và tương tác thuốc, nhật ký dùng thuốc, xử lý các điểm mới và bài toán kỹ thuật khó.** | **80%** |
| **2** | **Phạm Đức Thành** | **B23DCDT242** | Khảo sát ứng dụng trên thị trường, tham gia đánh giá yêu cầu và kiểm thử chức năng. | Giao diện phụ trợ, cài đặt cơ bản và liên hệ, kiểm thử các thao tác lưu thông tin, gọi điện và đổi vai trò. | **10%** |
| **3** | **Phùng Như Ý** | **B23DCDT299** | Chuẩn bị dữ liệu thuốc mẫu, hỗ trợ tổng hợp tài nguyên và tài liệu. | Hỗ trợ tài nguyên giao diện phụ trợ, kiểm thử giao diện, chuẩn bị tình huống minh họa và hoàn thiện tài liệu hướng dẫn sử dụng. | **10%** |
| | **Tổng cộng** | | | | **100%** |

Tỷ lệ và phạm vi phân công được nhóm xác định cho toàn bộ đồ án.

## Giới thiệu

MediRemind là đồ án Android native trong học phần **Phát triển ứng dụng cho các thiết bị di động**, Học viện Công nghệ Bưu chính Viễn thông (PTIT). Ứng dụng hỗ trợ gia đình chuyển thông tin từ đơn thuốc thành lịch nhắc, giúp người cao tuổi xem các cữ thuốc và ghi nhận đã uống, đồng thời giúp con cái theo dõi từ thiết bị của mình.

Tên hiển thị của bản ứng dụng thông thường là **Nhắc thuốc**. Hai thiết bị chạy cùng ứng dụng và chọn vai trò tương ứng khi bắt đầu.

| Thông tin | Giá trị |
| --- | --- |
| Tên dự án | MediRemind |
| Nhóm thực hiện | Nhóm 7 — App7 |
| Ngôn ngữ | Kotlin |
| Giao diện | Jetpack Compose, Material 3 |
| Android tối thiểu | Android 8.0, API 26 |
| Compile SDK / Target SDK | 35 / 35 |
| Phiên bản ứng dụng | 1.0 |
| Application ID | `com.example.mediremind` |

## Hai vai trò trong gia đình

| Vai trò | Thao tác chính |
| --- | --- |
| **Người cao tuổi — Bố/Mẹ** | Tạo mã ghép đôi, xem lịch uống thuốc, nghe lời nhắc tiếng Việt, xác nhận từng liều đã uống, xem liều còn chờ và gọi cho con khi đã có số liên hệ. |
| **Con cái / Người chăm sóc** | Nhập mã ghép đôi, nhập hoặc quét đơn, duyệt thuốc, xác nhận hoạt chất, xem cảnh báo, quản lý tủ thuốc, xem lịch và nhật ký theo ngày, thiết lập liên hệ và gọi cho Bố/Mẹ. |

## Chức năng chính

### Ghép đôi và đồng bộ hai thiết bị

- Bố/Mẹ khởi tạo hồ sơ và nhận mã dạng `BA-xxxx`.
- Con cái nhập mã cùng số điện thoại để kết nối với hồ sơ gia đình.
- Tủ thuốc được lưu trên Cloud Firestore và theo dõi qua snapshot listener.
- Máy Bố/Mẹ chuyển thuốc đã đồng bộ thành thuốc và lịch trong Room để hiển thị, đặt báo thức.
- Xác nhận đã uống được lưu cục bộ rồi gửi lên Firestore để máy Con cái theo dõi.
- Giao diện có phản hồi khi đang kết nối, chờ đồng bộ hoặc gặp lỗi.

### Tủ thuốc và lịch dùng thuốc

- Nhập tên thuốc, liều dùng, hướng dẫn, ngày bắt đầu và các mốc giờ.
- Hỗ trợ lịch hằng ngày, hằng tuần, hằng tháng, hằng năm và thuốc dùng khi cần.
- Lịch hằng tháng và hằng năm xử lý ngày cuối tháng, năm nhuận theo quy tắc trong `Recurrence`.
- Thuốc dùng khi cần được hiển thị riêng, không tạo một thời điểm báo thức cố định.
- Xem tủ thuốc và xác nhận trước khi xóa.
- Xem lịch hôm nay, dữ liệu theo ngày và lịch dự kiến tương lai.

### Báo thức và nhắc bằng tiếng Việt

- Sử dụng `AlarmManager` để đăng ký lời nhắc trước và báo đúng giờ cho lịch cố định.
- Nhắc trước 30 phút khi thời điểm đăng ký còn phù hợp.
- Kết hợp âm thanh, rung và `TextToSpeech` trong dịch vụ nhắc thuốc.
- Có giao diện nghe thử, điều chỉnh âm lượng và hỗ trợ cấu hình giọng đọc tiếng Việt.
- Theo dõi từng liều đến hạn hoặc chưa xác nhận để người dùng chọn đúng liều.
- Tính lại lịch khi khởi động lại máy, cập nhật ứng dụng, đổi giờ, đổi múi giờ hoặc thay đổi quyền báo thức.

### Quét đơn bằng CameraX và Gemini AI

1. Người chăm sóc chụp ảnh đơn bằng CameraX hoặc chọn ảnh từ thư viện.
2. Ứng dụng gửi ảnh đến Gemini để trích xuất các thuốc và thông tin liên quan.
3. `PrescriptionParser` phân tích kết quả và xử lý các trường chưa chắc chắn.
4. Người chăm sóc duyệt từng thuốc, đối chiếu tên, liều, hướng dẫn, tần suất và giờ dùng với đơn gốc.
5. Thuốc đi qua bước đối chiếu hoạt chất trước khi ghi vào tủ.

Thông tin buổi dùng như “sáng, tối” cần được người chăm sóc kiểm tra để thiết lập giờ cụ thể. Biểu mẫu giữ các trường cần bổ sung để người dùng hoàn thiện. Quá trình quét phụ thuộc mạng, cấu hình Gemini và chất lượng ảnh.

### Đối chiếu hoạt chất và tương tác thuốc

- Xác nhận hoạt chất của thuốc, bao gồm thuốc phối hợp nhiều thành phần.
- Chuẩn hóa tên hoạt chất để đối chiếu các thuốc mang tên thương mại khác nhau.
- Kiểm tra trùng hoạt chất giữa thuốc mới và thuốc đang có trong tủ.
- Tra cứu tương tác theo cặp hoạt chất, bao gồm các cặp trong thuốc phối hợp mới.
- Trình bày thuốc liên quan, mức cảnh báo, thông tin hướng dẫn và nguồn khi dữ liệu có sẵn.
- Báo rõ trường hợp hoạt chất nằm ngoài phạm vi bộ quy tắc.
- Yêu cầu bước đọc và xác nhận có chủ ý khi xuất hiện cảnh báo nghiêm trọng.

Luồng kiểm tra sử dụng quy tắc đóng gói trong `DrugInteractionSeed` thông qua `DrugSafetyService`. Phạm vi phát hiện phụ thuộc bộ dữ liệu và hoạt chất đã xác nhận.

### Nhật ký và khả năng làm việc khi mất mạng

- Mỗi liều được nhận diện theo lịch và ngày, giúp phân biệt các cữ của cùng một thuốc.
- Room lưu trạng thái đã uống trước khi gửi đi.
- Cờ `uploaded` cho phép xác định các bản ghi đang chờ đồng bộ.
- Khóa tài liệu nhật ký được tạo xác định để thao tác gửi lại cập nhật cùng bản ghi.
- Lịch đã tải về vẫn có thể đọc từ Room khi mất kết nối.
- Luồng đồng bộ kiểm tra metadata Firestore để tránh dùng kết quả cache rỗng làm căn cứ xóa lịch cục bộ.

## Kiến trúc và luồng dữ liệu

Ứng dụng tổ chức theo **MVVM kết hợp Repository**. Composable hiển thị trạng thái, ViewModel xử lý sự kiện và trạng thái màn hình, Repository làm việc với nguồn dữ liệu. `MediRemindApp` khởi tạo phụ thuộc, `MainActivity` tổ chức luồng vai trò và các thao tác gắn với hệ thống Android.

```mermaid
flowchart TD
    C["Giao diện Con cái"] --> CVM["CaregiverDashboardViewModel"]
    CVM --> FR["FirestoreRepository"]
    C --> CAM["CameraX và thư viện ảnh"]
    CAM --> AI["Gemini và PrescriptionParser"]
    AI --> REVIEW["Biểu mẫu duyệt thuốc"]
    REVIEW --> SAFETY["Đối chiếu hoạt chất và DrugSafetyService"]
    SAFETY --> CVM
    FR <--> CLOUD[("Cloud Firestore")]
    CLOUD <--> SYNC["FirestoreRepository trên máy Bố/Mẹ"]
    SYNC --> MR["MedicineRepository"]
    MR <--> ROOM[("Room")]
    ROOM --> HVM["HomeViewModel"]
    HVM --> E["Giao diện Bố/Mẹ"]
    E --> HVM
    HVM --> ROOM
    HVM --> SYNC
    MR --> SCHED["AndroidAlarmScheduler"]
    SCHED --> OS["AlarmManager và Receiver"]
    OS --> SERVICE["MedicineReminderService"]
    SERVICE --> VOICE["Âm thanh, rung, TextToSpeech"]
```

### Những bài toán kỹ thuật đã xử lý

| Bài toán | Cách triển khai |
| --- | --- |
| Hai người chăm sóc cùng ghi tủ | Snapshot tủ mang phiên bản. Giao dịch Firestore kiểm tra phiên bản mong đợi, ghi thay đổi và tăng phiên bản nguyên tử. Khi tủ đã đổi, luồng lưu yêu cầu đối chiếu lại dữ liệu. |
| Phân biệt dữ liệu cache và dữ liệu máy chủ | Repository dùng metadata và đọc máy chủ cho các thao tác cần xác nhận trạng thái từ xa. |
| Gửi nhật ký sau khi mất mạng | Ghi Room trước, giữ trạng thái chưa tải lên và gửi lại bằng khóa tài liệu ổn định. |
| Lịch thay đổi nhưng báo thức cũ còn tồn tại | Repository đối chiếu lịch sau đồng bộ, hủy đăng ký của các lịch đã mất và lập lại các lượt phù hợp. |
| Nhắc trước trùng với liều đã đến hạn | Dịch vụ quản lý trạng thái nhắc, ưu tiên lượt đến hạn và kiểm tra lại trước khi phát. |
| Người dùng mở lại app sau thời điểm đến hạn | `PendingDoseReminders` giữ các lượt còn chờ, `PreReminderLedger` theo dõi các lời nhắc trước đã phát. |
| AI đọc đơn thiếu dữ kiện | Parser xử lý các trường không chắc chắn, biểu mẫu yêu cầu người chăm sóc kiểm tra và bổ sung trước khi lưu. |
| Tên thương mại và thuốc phối hợp | Chuẩn hóa hoạt chất, kiểm tra phần giao giữa các tập thành phần và tra cứu từng cặp tương tác. |

## Công nghệ sử dụng

| Thành phần | Công nghệ / phiên bản khai báo |
| --- | --- |
| Ngôn ngữ và build | Kotlin 2.0.21, AGP 8.7.3, Gradle Wrapper 9.3.0, JVM target 17 |
| Sinh mã | KSP 2.0.21-1.0.28 |
| Giao diện | Compose BOM 2024.10.01, Material 3, Activity Compose 1.9.3 |
| Vòng đời và trạng thái | Lifecycle 2.8.7, ViewModel, StateFlow, Kotlin Coroutines |
| Dữ liệu cục bộ | Room 2.6.1, DataStore Preferences 1.1.1 |
| Đồng bộ | Cloud Firestore, Firebase BOM 33.6.0, Coroutines Play Services 1.9.0 |
| Chụp ảnh | CameraX 1.4.0 |
| AI | Google Generative AI SDK 0.9.0, mô hình cấu hình qua `GEMINI_MODEL` |
| Nhắc thuốc | AlarmManager, BroadcastReceiver, foreground service, MediaPlayer, TextToSpeech |
| Kiểm thử | JUnit 4.13.2, các ca kiểm thử Android trong `app/src/androidTest` |

## Lưu trữ dữ liệu

### Room

`AppDatabase` sử dụng tệp `medi_remind.db`, phiên bản 5.

| Bảng | Mục đích |
| --- | --- |
| `medicines` | Thông tin thuốc cục bộ và định danh thuốc từ xa. |
| `schedules` | Các mốc giờ và thông tin lịch gắn với thuốc. |
| `dose_logs` | Nhật ký từng lịch theo ngày, thời điểm xác nhận và trạng thái tải lên. |
| `drug_interactions` | Cấu trúc lưu dữ liệu quy tắc tương tác. Luồng kiểm tra hiện tại nạp quy tắc từ `DrugInteractionSeed`. |
| `medicine_safety` | Hồ sơ hoạt chất được xác nhận theo mã ghép và định danh thuốc. |

### Cloud Firestore

| Collection | Nội dung |
| --- | --- |
| `elderly_profiles` | Hồ sơ theo mã ghép, số liên hệ và thông tin khởi tạo. |
| `medicines` | Thuốc dùng chung của gia đình và tài liệu kỹ thuật quản lý phiên bản tủ. |
| `dose_logs` | Nhật ký xác nhận để người chăm sóc xem theo ngày. |

DataStore lưu vai trò, mã ghép và các tùy chọn liên hệ trên thiết bị. SharedPreferences phục vụ trạng thái nhắc trước và các liều còn chờ.

## Cấu trúc mã nguồn

```text
app/
  src/main/
    java/com/example/mediremind/
      MainActivity.kt
      MediRemindApp.kt
      alarm/              Báo thức, dịch vụ phát nhắc và giọng nói
      receiver/           Tiếp nhận báo thức và sự kiện hệ thống
      data/
        ai/               Gemini, phân tích đơn và chuẩn hóa hoạt chất
        local/            Room, DAO, Entity và tùy chọn thiết bị
        remote/           Firestore và mô hình trao đổi dữ liệu
        repository/       Quản lý thuốc, lịch lặp và lịch theo ngày
        safety/           Mô hình, quy tắc và dịch vụ kiểm tra an toàn
      ui/
        screens/          Các màn hình Compose
        viewmodel/        Trạng thái và xử lý sự kiện
        theme/            Chủ đề giao diện
    res/                  Chuỗi, hình và âm thanh
  src/test/               Kiểm thử đơn vị
  src/androidTest/        Kiểm thử trên thiết bị hoặc giả lập
docs/report/              Các phần báo cáo đồ án
reports/                  Hồ sơ kiểm thử và ghi nhận giới hạn
scripts/                  Công cụ chuẩn bị hai bản demo
```

## Cài đặt và chạy dự án

### 1. Chuẩn bị môi trường

- Android Studio có hỗ trợ cấu hình Kotlin và AGP của dự án.
- JDK có thể chạy Gradle Wrapper đang được ghim trong repo, đồng thời hỗ trợ biên dịch JVM target 17. Có thể dùng JBR đi kèm Android Studio phù hợp với Gradle 9.3.0.
- Android SDK Platform 35 và các SDK tools cần thiết.
- Thiết bị hoặc giả lập Android API 26 trở lên.
- Dự án Firebase có Cloud Firestore để sử dụng ghép đôi và đồng bộ.
- Khóa Gemini khi sử dụng chức năng quét và gợi ý bằng AI.

### 2. Lấy mã nguồn

```bash
git clone https://github.com/ThienHasagi/MediRemind.git
cd MediRemind
```

Mở thư mục này bằng Android Studio, chọn Gradle JDK phù hợp và thực hiện Gradle Sync.

### 3. Thiết lập Firebase

1. Tạo hoặc chọn một dự án Firebase và bật Cloud Firestore.
2. Đăng ký ứng dụng Android với package `com.example.mediremind`.
3. Tải cấu hình của dự án đó và đặt tại `app/google-services.json`.
4. Cấu hình Firestore Rules cho môi trường triển khai, kiểm tra quyền đọc/ghi ba collection ở trên và giao dịch cập nhật phiên bản tủ.
5. Hai thiết bị thử nghiệm sử dụng cấu hình trỏ về cùng dự án Firebase.

Gradle chỉ áp dụng Google Services khi có tệp cấu hình. Các thao tác ghép đôi và đồng bộ cần Firebase được cấu hình đầy đủ. Repo hiện chưa cung cấp bộ Firestore Rules triển khai sẵn.

### 4. Thiết lập Gemini

Có thể nhập khóa trong hộp cấu hình Gemini của ứng dụng hoặc khai báo cục bộ trong `local.properties`. Tham khảo `local.properties.example`.

```properties
sdk.dir=<duong_dan_Android_SDK_tren_may>
GEMINI_API_KEY=<khoa_Gemini_cua_ban>
GEMINI_MODEL=gemini-3.1-flash-lite
```

Giá trị mô hình trên là mặc định trong cấu hình dự án. Có thể thay đổi theo mô hình mà tài khoản có quyền truy cập. Khóa và cấu hình riêng được giữ ở máy phát triển thông qua các quy tắc `.gitignore`.

### 5. Build và chạy

Trên Windows, chạy trong thư mục dự án.

```powershell
.\gradlew.bat :app:assembleDebug
```

Trên macOS hoặc Linux, có thể gọi wrapper thông qua shell.

```bash
sh gradlew :app:assembleDebug
```

APK debug được tạo tại `app/build/outputs/apk/debug/app-debug.apk`. Có thể dùng nút Run trong Android Studio để cài trực tiếp lên thiết bị.

### 6. Chuẩn bị hai bản demo trên cùng thiết bị

Dự án có hai build type với application ID riêng để giữ dữ liệu cục bộ độc lập.

| Build type | Application ID | Tên hiển thị |
| --- | --- | --- |
| `demoParent` | `com.example.mediremind.demo.parent` | Nhắc thuốc - Bố mẹ |
| `demoChild` | `com.example.mediremind.demo.child` | Nhắc thuốc - Con cái |

Sau khi đã cấu hình Firebase và tải các dependency cần thiết, chạy script PowerShell để chuẩn bị cấu hình và build hai APK.

```powershell
.\scripts\prepare-phone-demo.ps1 -BuildOnly
```

Script dùng Gradle ở chế độ offline nên cần hoàn thành tải dependency trước. Khi muốn cài qua USB, bật USB debugging, xác nhận quyền kết nối và chạy script với serial của thiết bị.

```powershell
.\scripts\prepare-phone-demo.ps1 -DeviceSerial <serial>
```

Trong từng bản, người dùng vẫn chọn đúng vai trò Bố/Mẹ hoặc Con cái khi bắt đầu.

## Hướng dẫn sử dụng

### Trên điện thoại Bố/Mẹ

1. Mở ứng dụng và chọn **Tôi là Bố / Mẹ**.
2. Chờ tạo hồ sơ, đọc mã ghép trên màn hình lịch cho người chăm sóc.
3. Cho phép thông báo và cấp quyền báo thức chính xác khi ứng dụng yêu cầu.
4. Nghe thử âm thanh, kiểm tra âm lượng và giọng đọc tiếng Việt trên thiết bị.
5. Sau khi Con cái thêm thuốc, kiểm tra tên, liều, hướng dẫn và giờ trong lịch.
6. Khi thực sự đã uống, bấm xác nhận ở đúng thẻ hoặc đúng liều còn chờ.
7. Nếu đang mất mạng, theo dõi trạng thái lưu cục bộ và chờ gửi lại khi có kết nối.

### Trên điện thoại Con cái / Người chăm sóc

1. Chọn **Tôi là Con cái**, nhập mã trên máy Bố/Mẹ và số điện thoại liên hệ.
2. Mở tủ thuốc, chọn nhập thủ công hoặc quét đơn bằng AI.
3. Kiểm tra từng trường dựa trên đơn gốc và hướng dẫn của bác sĩ/dược sĩ.
4. Đối chiếu đủ hoạt chất, đọc kết quả kiểm tra trùng và tương tác.
5. Hoàn thành bước lưu, chờ xác nhận và kiểm tra thuốc đã xuất hiện trên máy Bố/Mẹ.
6. Vào lịch và nhật ký, chọn đúng ngày để xem các lượt đã xác nhận.
7. Thiết lập số điện thoại Bố/Mẹ trong cài đặt để sử dụng gọi nhanh.
8. Khi đơn được điều chỉnh, xác minh lại thông tin chuyên môn trước khi thay đổi tủ thuốc.

## Quyền Android

| Quyền / khả năng | Mục đích |
| --- | --- |
| Internet và trạng thái mạng | Gọi Gemini, đọc và ghi Firestore, phản hồi kết nối. |
| Thông báo | Hiển thị lời nhắc và trạng thái dịch vụ trên các phiên bản Android liên quan. |
| Báo thức chính xác | Đăng ký thời điểm nhắc thuốc với hệ thống. |
| Camera | Chụp đơn thuốc. |
| Điện thoại | Thực hiện thao tác gọi trực tiếp do người dùng chọn. |
| Khởi động hoàn tất | Khôi phục đăng ký lịch sau khi thiết bị khởi động lại. |
| Foreground service, rung, wake lock và full-screen intent | Hỗ trợ luồng phát nhắc và hiển thị cảnh báo, phụ thuộc quyền và chính sách của hệ điều hành. |

## Kiểm thử

Chạy bộ kiểm thử đơn vị bằng lệnh sau.

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

Các nhóm kiểm thử nằm trong `app/src/test`, bao gồm quy tắc lịch lặp, lịch theo ngày, chính sách nhắc liều, phân tích kết quả AI, chuẩn hóa hoạt chất, kiểm tra tương tác và logic dữ liệu từ xa.

`app/src/androidTest` chứa các ca kiểm thử tích hợp và công cụ chạy thử theo kịch bản. Một số kịch bản cần thiết bị, Firebase hoặc Firestore Emulator và dữ liệu chuẩn bị tương ứng. Cấu hình hiện tại sử dụng runner tùy chỉnh `PrescriptionScanInstrumentation` nên cần đọc kịch bản trước khi chạy bộ kiểm thử Android.

Hồ sơ kiểm thử tủ thuốc và các giới hạn của phép đo được trình bày trong [báo cáo kiểm thử](reports/kiem-thu-tu-thuoc-2026-12-16.md). Kết quả trong hồ sơ gắn với thiết bị, dữ liệu và môi trường đã ghi nhận.

## Giới hạn hiện tại và hướng phát triển

| Giới hạn hiện tại | Hướng phát triển |
| --- | --- |
| Mã ghép ngắn dùng để liên kết hồ sơ gia đình. | Bổ sung đăng nhập, xác minh ghép đôi, phân quyền và quản lý thiết bị. |
| Dữ liệu tương tác giới hạn theo bộ quy tắc đóng gói. | Mở rộng dữ liệu có nguồn, quy trình duyệt chuyên môn và quản lý phiên bản. |
| Gemini phụ thuộc ảnh đầu vào, mạng và tài khoản dịch vụ. | Cải thiện phát hiện trường thiếu, luồng duyệt và chất lượng nhận dạng. |
| Báo thức phụ thuộc trạng thái máy, quyền và cấu hình hệ thống. | Mở rộng kiểm thử trên các hãng thiết bị và cải thiện hướng dẫn thiết lập. |
| Xác nhận nhật ký là thao tác do người dùng thực hiện. | Bổ sung cơ chế theo dõi phù hợp với gia đình và báo cáo tổng hợp. |
| Việc triển khai Firebase cần cấu hình riêng. | Hoàn thiện Rules, kiểm thử quyền trên môi trường thật và quy trình phát hành. |

## Khuyến cáo an toàn y tế

> **Người cao tuổi cần có sự đồng hành của Con cái/Người chăm sóc khi thiết lập và theo dõi lịch thuốc. Luôn tuân thủ chỉ định của bác sĩ và hướng dẫn của dược sĩ. Không tự thay đổi liều lượng, ngừng thuốc hoặc uống bù dựa hoàn toàn vào kết quả quét AI hay trạng thái trên ứng dụng.**

Ảnh đơn được gửi đến Gemini khi sử dụng chức năng AI. Gia đình cần đồng thuận trước khi gửi và kiểm tra lại thông tin trích xuất. Cảnh báo tương tác phụ thuộc dữ liệu hiện có. Các quyết định điều trị cần được người có chuyên môn đánh giá dựa trên tình trạng cụ thể của người bệnh.

## Tài liệu của dự án

- [Trang bìa và phần công việc chung](docs/report/01_trang_bia_va_phan_1.md)
- [Kết quả từng thành viên](docs/report/02_phan_2_ket_qua_thanh_vien.md)
- [Sản phẩm, hướng dẫn sử dụng và khuyến cáo y tế](docs/report/03_san_pham_huong_dan_va_khuyen_cao_y_te.md)
- [Báo cáo kiểm thử tủ thuốc](reports/kiem-thu-tu-thuoc-2026-12-16.md)
- [Cấu hình Gradle của ứng dụng](app/build.gradle.kts)
- [Script chuẩn bị demo hai vai trò](scripts/prepare-phone-demo.ps1)
