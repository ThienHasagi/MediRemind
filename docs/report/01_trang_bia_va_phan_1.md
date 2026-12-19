**HỌC VIỆN CÔNG NGHỆ BƯU CHÍNH VIỄN THÔNG**  
**KHOA CÔNG NGHỆ THÔNG TIN**

# BÁO CÁO BÀI TẬP NHÓM CUỐI KỲ

**Học phần** · Phát triển ứng dụng cho các thiết bị di động

**Đề tài** · ỨNG DỤNG THEO DÕI LỊCH UỐNG THUỐC VÀ QUẢN LÝ ĐƠN THUỐC (MediRemind)

**Giảng viên hướng dẫn** · [Điền họ tên giảng viên]  
**Nhóm lớp / Nhóm bài tập** · [Điền nhóm lớp] / [Điền nhóm bài tập]  
**Học kỳ / Năm học** · [Điền học kỳ và năm học]  
**Địa điểm, thời gian nộp** · [Điền địa điểm, tháng và năm]

### Bảng thống kê tỷ lệ đóng góp

| STT | Họ và tên | Phần việc tham gia chung cả nhóm | Phần công việc cá nhân | Ước tính % đóng góp |
|---:|---|---|---|---:|
| 1 | **Hà Trường Thiện** · B23DCVT404 | Chủ trì kiến trúc, thiết kế Room và Firestore, tích hợp và nghiệm thu luồng từ đơn thuốc đến nhật ký (18%). | Lịch lặp, báo thức, phục hồi, giọng nhắc và liều chưa xác nhận (18%). Quét và duyệt đơn CameraX–Gemini (14%). Chuẩn hóa hoạt chất, kiểm tra trùng và tương tác (15%). Ghép đôi, đồng bộ hai vai trò, nhật ký và giao dịch phiên bản tủ (15%). | **80%** |
| 2 | **Phạm Đức Thành** · B23DCDT242 | Khảo sát ứng dụng cùng lĩnh vực, tổng hợp ưu điểm, hạn chế và tiêu chí so sánh (3%). | Giao diện cài đặt liên hệ và hộp xác nhận đổi vai trò bên Con cái (4%). Kiểm thử nhập số, lưu liên hệ, quyền gọi và đặt lại vai trò (3%). | **10%** |
| 3 | **Phùng Như Ý** · B23DCDT299 | Chuẩn bị dữ liệu thuốc và đơn mô phỏng (3%). Tổng hợp ảnh, biên tập hướng dẫn hai vai trò (2%). | Trình bày thẻ mã ghép, trạng thái danh sách rỗng và tài nguyên giao diện phụ trợ (3%). Kiểm thử khả năng đọc, nhãn nút và phản hồi giao diện bằng dữ liệu mẫu (2%). | **10%** |
| | **Tổng cộng** | | | **100%** |

Các tỷ lệ trong từng ô tính trên toàn bộ khối lượng đồ án. Kết quả theo từng cá nhân được trình bày ở [Phần 2](02_phan_2_ket_qua_thanh_vien.md).

# Phần 1 – Công việc chung của nhóm

## a. Lý do lựa chọn của ứng dụng

### Bài toán và đối tượng phục vụ

Trong một gia đình, người giữ đơn thuốc, người sắp xếp giờ nhắc và người trực tiếp uống thuốc có thể là những người khác nhau. Nếu con cái chụp đơn rồi gửi qua tin nhắn, Bố/Mẹ vẫn phải tự chuyển từng dòng thành lịch. Ngược lại, một báo thức đã reo chưa cho con cái biết Bố/Mẹ đã xác nhận liều nào. Với người cao tuổi sử dụng nhiều thuốc, danh sách có tên, liều lượng và thời điểm dùng là căn cứ để trao đổi với bác sĩ, dược sĩ. [FDA, *5 Medication Safety Tips for Older Adults*](https://www.fda.gov/consumers/consumer-updates/5-medication-safety-tips-older-adults)

Nhóm chọn hai tác nhân có trách nhiệm rõ ràng. **Người chăm sóc** giữ đơn gốc, chuẩn bị lịch và theo dõi nhật ký. **Người cao tuổi** đọc thông tin của đúng liều, nhận lời nhắc và chủ động ghi nhận sau khi đã uống. Chẳng hạn, trong một đơn mô phỏng, thuốc thứ nhất có hai giờ cụ thể và thuốc thứ hai chỉ dùng khi cần. Sản phẩm phải tạo hai mốc cho thuốc thứ nhất, vẫn hiển thị thuốc thứ hai trong danh sách, và giúp người chăm sóc nhận ra lần nào đã có xác nhận.

### Đối chiếu với ứng dụng trên thị trường

| Ứng dụng và phạm vi khảo sát | Ưu điểm phù hợp với bài toán | Hạn chế đối với tình huống của nhóm |
|---|---|---|
| **Medisafe**, tính năng Medfriend | Người thân có thể nhận thông báo khi người dùng chưa phản hồi nhắc liều. Cơ chế này phù hợp với gia đình muốn theo dõi từ xa. | Theo tài liệu của hãng, Medfriend có quyền xem. Phần việc con cái chủ động thiết lập lịch trên điện thoại của mình cần một luồng quản lý khác. Khoảng gửi nhắc cho Medfriend được hãng ấn định. [Medisafe Help Center](https://help-center.medisafe.com/en/articles/8097801-what-is-a-medfriend-and-how-does-the-feature-work) |
| **MyTherapy**, nhắc thuốc và nhật ký | Ghi nhận lần dùng hoặc bỏ qua, cho phép ghi chú và tổng hợp nhật ký. Người dùng có thể chia sẻ kế hoạch dùng thuốc và nhật ký với bác sĩ qua mã một lần. | Bản Android trên Google Play có quảng cáo và mua hàng trong ứng dụng, hai yếu tố cần xem xét khi bố trí thao tác cho người cao tuổi. Luồng chia sẻ được hãng mô tả là cho bác sĩ xem qua mã một lần. Quyền nhập đơn từ máy người con là tiêu chí còn thiếu bằng chứng trong tài liệu khảo sát. [MyTherapy](https://www.mytherapyapp.com/) · [Bản Android](https://play.google.com/store/apps/details?id=eu.smartpatient.mytherapy&hl=en&gl=US) |
| **MediRemind**, bản Android của nhóm | Con cái nhập hoặc quét đơn, đối chiếu hoạt chất, lưu tủ. Bố/Mẹ nhận lịch ở thiết bị của mình, nghe nhắc bằng tiếng Việt và xác nhận từng liều. | Ghép lần đầu và ghi tủ cần kết nối Firestore. Quét ảnh phụ thuộc Gemini và chất lượng ảnh. Phạm vi phát hiện tương tác phụ thuộc bộ quy tắc đóng gói. [Bộ điều hướng hai vai trò](../../app/src/main/java/com/example/mediremind/MainActivity.kt#L211) |

Điểm nhóm tập trung là **bàn giao trách nhiệm giữa hai thiết bị**. Một thay đổi trên tủ thuốc phải trở thành lịch nhắc trên máy Bố/Mẹ. Một lần xác nhận trên máy Bố/Mẹ phải trở về đúng thuốc, đúng ngày trong nhật ký Con cái. Các yêu cầu và quyết định thiết kế dưới đây xuất phát từ hai chiều bàn giao này.

## b. Mô tả yêu cầu chung của ứng dụng

### Yêu cầu chức năng

| Mã | Tác nhân và chức năng | Kết quả có thể quan sát |
|---|---|---|
| F01 | Bố/Mẹ tạo hồ sơ. Con cái nhập mã ghép và số liên hệ. | Hai thiết bị hiển thị cùng mã. Ứng dụng báo lỗi nếu mã nhập không tồn tại. |
| F02 | Con cái thêm thuốc thủ công, chọn ngày bắt đầu, kiểu lặp và các mốc giờ. | Thuốc xuất hiện trong tủ. Mốc hợp lệ được chuyển thành lịch trên máy Bố/Mẹ. Thuốc khi cần có nhóm hiển thị riêng. |
| F03 | Con cái chụp đơn hoặc chọn ảnh, duyệt từng kết quả. | Tên, liều, cách dùng và lịch đọc được điền vào biểu mẫu. Trường chưa rõ cần được kiểm tra với đơn gốc. |
| F04 | Con cái đối chiếu hoạt chất của thuốc mới với tủ hiện có. | Giao diện phân biệt trùng hoạt chất, tương tác có quy tắc và hoạt chất thiếu dữ liệu. Cảnh báo nghiêm trọng có bước xác nhận riêng. |
| F05 | Bố/Mẹ nhận nhắc trước giờ và khi đến giờ cho các liều có lịch cố định. | Có thể nghe thử âm thanh. Khi đến hạn, ứng dụng trình bày tên thuốc, liều và mốc cần xác nhận. |
| F06 | Bố/Mẹ ghi nhận đã uống từng liều. Con cái xem lịch theo ngày. | Trên máy Bố/Mẹ có thời điểm xác nhận. Trên máy Con cái, ngày quá khứ hiển thị nhật ký đã có, hôm nay có cả lịch và xác nhận, ngày tương lai hiển thị lịch dự kiến. |
| F07 | Con cái quản lý tủ, cập nhật liên hệ và đặt lại vai trò trên máy mình. Hai bên gọi nhanh khi đã có số. | Xóa thuốc và đặt lại vai trò có hộp xác nhận. Thao tác gọi trực tiếp phụ thuộc số hợp lệ và quyền Điện thoại. |

### Yêu cầu phi chức năng

| Yêu cầu | Tiêu chí kiểm tra và phạm vi |
|---|---|
| Khả năng đọc và thao tác | Thẻ thuốc trình bày tên, liều, hướng dẫn và nút xác nhận bằng chữ. Trạng thái đã uống có cả nhãn và thời điểm. Kiểm tra được với tên dài, danh sách rỗng và cỡ chữ hệ thống lớn. |
| Tính liên tục của lịch | Khi mất mạng, lịch đã đồng bộ vẫn đọc được từ Room. Khi khởi động lại hoặc thay đổi giờ hệ thống, các lịch hoạt động phải được tính lại nếu hệ thống cho phép báo thức chính xác. |
| Tính nhất quán | Bấm xác nhận nhiều lần cho cùng lịch/ngày chỉ tạo một trạng thái đã uống. Khi hai phiên cùng thay đổi tủ, phiên dùng dữ liệu cũ phải đối chiếu lại trước khi lưu. |
| Phản hồi khi chờ | Màn hình phân biệt đọc dữ liệu, chờ tủ đồng bộ, chờ máy chủ xác nhận lưu và lỗi có thể thử lại. Chỉ đo độ trễ cùng với thiết bị, mạng và điểm đầu/cuối của phép đo. |
| Minh bạch khi xử lý dữ liệu sức khỏe | Màn quét cho biết ảnh sẽ được gửi tới Google. Người chăm sóc có thể nhập tay. Cảnh báo tương tác hiển thị hoạt chất liên quan, nguồn tham khảo khi có quy tắc, và phạm vi còn thiếu dữ liệu. |

### Biểu đồ use case tổng quát

```mermaid
flowchart LR
    E["Người cao tuổi"]
    C["Con cái hoặc người chăm sóc"]
    subgraph SYS["MediRemind"]
        Pair(["Ghép đôi hai thiết bị"])
        Add(["Nhập thuốc hoặc quét đơn"])
        Check(["Đối chiếu hoạt chất"])
        Manage(["Xem tủ và xóa thuốc"])
        Alarm(["Xem lịch và nhận nhắc"])
        Taken(["Xác nhận đã uống"])
        History(["Xem lịch và nhật ký theo ngày"])
        Contact(["Quản lý liên hệ và gọi nhanh"])
    end
    E --- Pair
    C --- Pair
    C --- Add
    Add -.->|khi lưu thuốc| Check
    C --- Manage
    E --- Alarm
    E --- Taken
    C --- History
    E ---|gọi cho con| Contact
    C ---|cập nhật số và gọi| Contact
```

*Hình 1.1. Hai tác nhân và các mục tiêu sử dụng chính. Đối chiếu hoạt chất thuộc luồng lưu thuốc, áp dụng cho cả nhập tay và quét ảnh.*

## c. Phân tích lựa chọn kiến trúc, công nghệ và mô hình thiết kế

### Từ yêu cầu đến cách tổ chức ứng dụng

MediRemind là ứng dụng Android native, package `com.example.mediremind`, gồm một module `:app`. Ở tầng giao diện, mô hình phù hợp để mô tả mã là **MVVM kết hợp Repository**. Composable hiển thị trạng thái và phát sự kiện, ViewModel quản lý trạng thái theo vai trò, còn Repository thực hiện truy vấn hoặc thay đổi dữ liệu. `MediRemindApp` khởi tạo các phụ thuộc bằng `lazy`. `MainActivity` tạo các ViewModel qua factory và điều hướng bằng `MediRemindRoleRouter`. Các thao tác quyền Android, gọi điện và một số callback cài đặt đi trực tiếp qua Activity. [Module ứng dụng](../../settings.gradle.kts#L17) · [MediRemindApp](../../app/src/main/java/com/example/mediremind/MediRemindApp.kt#L10) · [MainActivity](../../app/src/main/java/com/example/mediremind/MainActivity.kt#L211)

Bố/Mẹ cần tra lịch ngay cả lúc mạng chập chờn, vì vậy `HomeViewModel` quan sát Room sau khi thuốc từ xa đã được chuyển thành lịch cục bộ. Con cái cần biết tủ vừa thay đổi trên thiết bị khác, nên `CaregiverDashboardViewModel` quan sát ảnh chụp dữ liệu Firestore và nhật ký theo ngày. Báo thức phải tiếp tục có hiệu lực khi người dùng rời giao diện, vì vậy trách nhiệm gọi báo thức được giao cho Android, còn các quy tắc tính ngày nằm trong mã Kotlin để kiểm thử độc lập. [HomeViewModel](../../app/src/main/java/com/example/mediremind/ui/viewmodel/HomeViewModel.kt#L57) · [CaregiverDashboardViewModel](../../app/src/main/java/com/example/mediremind/ui/viewmodel/CaregiverDashboardViewModel.kt#L78)

```mermaid
flowchart TB
    subgraph CHILD["Thiết bị Con cái"]
        CUI["Compose và biểu mẫu duyệt từng thuốc"]
        Scan["CameraCaptureScreen và PrescriptionParser"]
        CVM["CaregiverDashboardViewModel"]
        Safe["DrugSafetyService và DrugSafetyChecker"]
        SDB[("Room · hồ sơ hoạt chất đã xác nhận")]
        CR["FirestoreRepository"]
        CUI --> Scan
        Scan -->|kết quả điền form| CUI
        CUI --> CVM
        CVM --> Safe
        Safe --> SDB
        CVM --> CR
    end
    G["Google Gemini"]
    Cloud[("Cloud Firestore")]
    Scan <-->|ảnh đơn và JSON| G
    Safe -.->|gợi ý hoạt chất khi được yêu cầu| G
    CR <-->|tủ thuốc và nhật ký| Cloud
    subgraph PARENT["Thiết bị Bố/Mẹ"]
        PR["FirestoreRepository"]
        HVM["HomeViewModel"]
        Repo["MedicineRepository"]
        PDB[("Room · thuốc, lịch và nhật ký")]
        HUI["ElderlyHomeScreen"]
        Sched["AndroidAlarmScheduler"]
        OS["AlarmManager và các receiver"]
        Sound["MedicineReminderService"]
        PR <--> HVM
        HVM <--> Repo
        Repo <--> PDB
        HUI <--> HVM
        Repo --> Sched
        Sched --> OS
        OS --> Sound
    end
    Cloud <-->|thuốc về máy và xác nhận gửi lên| PR
```

*Hình 1.2. Thành phần chính trên hai thiết bị. Hai máy chạy cùng mã ứng dụng. Mỗi máy giữ dữ liệu cục bộ của mình. Firestore liên kết dữ liệu dùng chung qua mã ghép.*

### Công nghệ đối chiếu từ cấu hình build

| Nhóm | Thành phần và phiên bản khai báo | Vai trò |
|---|---|---|
| Build | Kotlin `2.0.21`, Android Gradle Plugin `8.7.3`, Gradle Wrapper `9.3.0`, KSP `2.0.21-1.0.28`, Java/JVM `17` | Biên dịch ứng dụng và sinh mã Room. Bản `1.0` dùng `minSdk 26`, `targetSdk 35`, `compileSdk 35`. |
| Giao diện | Compose BOM `2024.10.01`, Material 3, Activity Compose `1.9.3`, Lifecycle `2.8.7` | Quan sát `StateFlow` theo vòng đời. Navigation Compose `2.8.4` có trong Gradle, còn chuyển màn chính dùng trạng thái vai trò và `CaregiverScreen`. |
| Dữ liệu | Room `2.6.1`, DataStore Preferences `1.1.1`, Firebase BOM `33.6.0`, Cloud Firestore, Coroutines Play Services `1.9.0` | Lưu cục bộ, nghe thay đổi và chờ kết quả tác vụ Firebase. Gradle cũng khai báo Firebase Analytics. |
| Ảnh và AI | CameraX `1.4.0` gồm camera2, lifecycle và view. SDK `com.google.ai.client.generativeai:generativeai:0.9.0` | Chụp hoặc đọc ảnh, gọi Gemini và phân tích JSON. Tên mô hình do `BuildConfig.GEMINI_MODEL` cung cấp, giá trị mặc định trong Gradle là `gemini-3.1-flash-lite`. |
| Báo thức và âm thanh | `AlarmManager`, `PendingIntent`, `BroadcastReceiver`, foreground service `mediaPlayback`, `MediaPlayer` và `TextToSpeech` | Đăng ký thời điểm, xử lý sự kiện hệ thống, phát âm thanh và đọc tiếng Việt. |
| Kiểm thử | JUnit `4.13.2` và Android Instrumentation với runner `PrescriptionScanInstrumentation` | Kiểm tra quy tắc bằng JVM và kiểm tra luồng Android. Hai build type `demoParent`, `demoChild` có mã gói khác nhau để mô phỏng hai vai trò độc lập trên một máy. |

Nguồn phiên bản và cấu hình gồm [plugin cấp dự án](../../build.gradle.kts), [Gradle Wrapper](../../gradle/wrapper/gradle-wrapper.properties), [Gradle của app](../../app/build.gradle.kts) và [AndroidManifest](../../app/src/main/AndroidManifest.xml).

## d. Cơ sở dữ liệu

### Dữ liệu cục bộ và quan hệ thực thể

`AppDatabase` mở tệp `medi_remind.db`, phiên bản **5**, gồm năm Entity và ba DAO. Đơn có nhiều thuốc tạo nhiều bản ghi thuốc sau khi duyệt. Mỗi mốc giờ của một thuốc trở thành một lịch riêng ở máy Bố/Mẹ. Nhật ký gắn với **lịch và ngày** để hai cữ của cùng một thuốc có thể được xác nhận độc lập. [AppDatabase](../../app/src/main/java/com/example/mediremind/data/local/AppDatabase.kt#L13) · [MedicineDao](../../app/src/main/java/com/example/mediremind/data/local/MedicineDao.kt#L83) · [DoseLogDao](../../app/src/main/java/com/example/mediremind/data/local/DoseLogDao.kt#L22)

```mermaid
erDiagram
    medicines ||--o{ schedules : "có mốc nhắc"
    medicines ||--o{ dose_logs : "được ghi nhận"
    schedules ||--o{ dose_logs : "có nhật ký theo ngày"
    medicines {
        long id PK
        string remoteId
        string name
        string dosage
        string instruction
        string repeatType
        long startDateEpochDay
        string notes
        string activeIngredientsJson
        string ingredientStatus
        long createdAt
    }
    schedules {
        long id PK
        long medicineId FK
        string reminderTime
        boolean isActive
    }
    dose_logs {
        long id PK
        long medicineId FK
        long scheduleId FK
        long dateEpochDay
        boolean isTaken
        long takenTimestamp
        boolean uploaded
    }
    drug_interactions {
        string ingredientA PK
        string ingredientB PK
        string severity
        string effect
        string recommendation
        string sourceUrl
        string datasetVersion
    }
    medicine_safety {
        string pairCode PK
        string medicineId PK
        string medicineName
        string ingredientsJson
        string source
        long confirmedAt
    }
```

*Hình 1.3. ERD Room. Hai thuộc tính đánh dấu PK trong cùng một bảng an toàn tạo thành một khóa chính ghép. Các đường quan hệ thể hiện khóa ngoại được khai báo trong mã.*

| Bảng và Entity | Quy tắc lưu trữ hoặc truy vấn đáng chú ý |
|---|---|
| `medicines` · `MedicineEntity` | Khóa nội bộ `id` tự sinh. `remoteId` kiểu chuỗi có thể trống với dữ liệu cục bộ. `MedicineDao` dùng ID từ xa để nhận diện thuốc khi đồng bộ. |
| `schedules` · `ScheduleEntity` | `medicineId` tham chiếu `medicines.id` với xóa liên đới. `MedicineDao` quản lý cả thuốc lẫn các mốc giờ. |
| `dose_logs` · `DoseLogEntity` | Hai khóa ngoại đều có xóa liên đới. Chỉ mục duy nhất `(scheduleId, dateEpochDay)` ngăn hai dòng cho cùng lượt. `takenTimestamp` có thể rỗng. `DoseLogDao` đọc dòng đã xác nhận và chưa tải lên để gửi. |
| `drug_interactions` · `DrugInteractionEntity` | Khóa ghép là hai hoạt chất. Bảng khai báo cấu trúc mức độ, hệ quả, khuyến nghị, nguồn và phiên bản. Trong luồng đang chạy, `DrugSafetyService` nạp quy tắc trực tiếp từ `DrugInteractionSeed.rules()`. |
| `medicine_safety` · `MedicineSafetyEntity` | `DrugSafetyDao` đọc và ghi hồ sơ hoạt chất theo mã ghép và ID thuốc dạng chuỗi. Tên trường `medicineId` ở đây mang định danh của thuốc trong tủ từ xa. |

Migration `3→4` bổ sung hoạt chất cho thuốc và tạo hai bảng an toàn. Migration `4→5` bổ sung `uploaded` cùng chỉ mục phục vụ truy vấn nhật ký chờ gửi. Cấu hình cho phép tạo lại dữ liệu khi nâng từ phiên bản 1 hoặc 2. Khi các mốc giờ của thuốc từ xa thay đổi, `replaceRemoteMedicines` thay tập lịch ở Room. Nhật ký cục bộ liên kết với hàng lịch bị xóa chịu ràng buộc xóa liên đới. Đây là lý do cần phân biệt lịch cục bộ hiện hành với lịch sử đã ghi lên Firestore. [Định nghĩa khóa ngoại](../../app/src/main/java/com/example/mediremind/data/local/DoseLogEntity.kt#L9) · [Thay lịch](../../app/src/main/java/com/example/mediremind/data/local/MedicineDao.kt#L100) · [DAO an toàn](../../app/src/main/java/com/example/mediremind/data/safety/DrugSafetyDao.kt) · [Nguồn quy tắc đang dùng](../../app/src/main/java/com/example/mediremind/data/safety/DrugSafetyService.kt#L29)

### Cấu trúc Cloud Firestore và các hình thức lưu khác

```mermaid
flowchart TB
    DB["Cloud Firestore"]
    DB --> P["elderly_profiles"]
    DB --> M["medicines"]
    DB --> L["dose_logs"]
    P --> PP["ID là mã BA-xxxx · số liên hệ và thời điểm tạo"]
    M --> MD["ID thuốc · pairCode, scheduleTimes và hoạt chất"]
    M --> RV["ID có tiền tố cabinet-revision: · cabinetRevision"]
    L --> DL["ID ghép từ pairCode, dateEpochDay và scheduleId"]
```

*Hình 1.4. Ba collection cấp gốc. Tài liệu phiên bản tủ và tài liệu thuốc cùng nằm trong collection `medicines`.*

| Collection | Định danh, dữ liệu và chiều sử dụng |
|---|---|
| `elderly_profiles` | Tài liệu có ID là mã ghép, chứa `pairCode`, `emergencyPhone`, `createdAt` và `serverCreatedAt`. Bố/Mẹ tạo hồ sơ. Con cái tìm hồ sơ rồi cập nhật số liên hệ. |
| `medicines` | Tài liệu thuốc có `pairCode`, `name`, `dosage`, `instruction`, `scheduleTimes`, `repeatType`, `startDateEpochDay` và các trường xác nhận hoạt chất. Tài liệu kỹ thuật có ID `cabinet-revision:<MÃ_GHÉP>` ghi `cabinetRevision`. Khi dựng danh sách, repository tách tài liệu phiên bản ra khỏi thuốc. |
| `dose_logs` | ID theo mẫu `{pairCode}_{dateEpochDay}_{scheduleId}`. Ngoài ngày, lịch và thời điểm xác nhận, dữ liệu có `remoteMedicineId`, tên, liều và giờ nhắc, giúp máy Con cái đối chiếu đúng thuốc kể cả khi trùng tên. |

Preferences DataStore `user_preferences` lưu vai trò, mã ghép và các số liên hệ. SharedPreferences `pre-dose-reminders` lưu dấu đã phát, `pending-dose-reminders` lưu những lượt đến hạn còn chờ. Khóa Gemini do người dùng nhập được `GeminiSettings` mã hóa bằng AES-GCM với khóa trong Android Keystore rồi ghi vào `noBackupFilesDir`. Mã cũng hỗ trợ khóa mặc định từ `BuildConfig`. Báo cáo và hình minh họa chỉ cần thể hiện trạng thái cấu hình. [FirestoreRepository](../../app/src/main/java/com/example/mediremind/data/remote/FirestoreRepository.kt#L417) · [UserPreferences](../../app/src/main/java/com/example/mediremind/data/local/UserPreferences.kt#L17) · [GeminiSettings](../../app/src/main/java/com/example/mediremind/data/ai/GeminiSettings.kt#L14)

## e. Tổng quan các nội dung mới và khó mà nhóm đã thực hiện

**1. Khôi phục đúng lượt báo thức.** Android xóa các đăng ký báo thức sau khi máy khởi động lại. Nhóm giữ lịch trong Room và tính lại lượt tương lai từ kiểu lặp, ngày bắt đầu, giờ và nhật ký đã uống. Mỗi lịch cố định có thể có hai `PendingIntent` với định danh riêng cho nhắc trước và báo đúng giờ. `BootReceiver` cũng xử lý cập nhật gói, thay giờ, đổi múi giờ và thay đổi quyền báo thức. Khi thiếu quyền, giao diện Bố/Mẹ cung cấp đường dẫn mở cài đặt. [AndroidAlarmScheduler](../../app/src/main/java/com/example/mediremind/alarm/AndroidAlarmScheduler.kt#L77) · [BootReceiver](../../app/src/main/java/com/example/mediremind/receiver/BootReceiver.kt#L11) · [Tài liệu Android về AlarmManager](https://developer.android.com/reference/android/app/AlarmManager)

**2. Phân biệt lời nhắc sắp đến với liều đã đến hạn.** Nếu hai thuốc có giờ gần nhau, người dùng có thể đang nghe lời nhắc trước của thuốc thứ nhất khi thuốc thứ hai đã đến giờ. `MedicineReminderService` ưu tiên lượt đến hạn, kiểm tra lại lịch trước khi nói và theo dõi sự kiện đã uống để dừng âm thanh. `PreReminderLedger` dùng ID lịch và thời điểm đến hạn để nhận diện lần phát lặp. `PendingDoseReminders` lưu riêng từng lượt qua ngày để người dùng chọn đúng liều khi mở lại ứng dụng. [Dịch vụ phát nhắc](../../app/src/main/java/com/example/mediremind/alarm/MedicineReminderService.kt#L69) · [Lưu dấu đã phát](../../app/src/main/java/com/example/mediremind/alarm/PreReminderLedger.kt) · [Khôi phục lượt chờ](../../app/src/main/java/com/example/mediremind/alarm/PendingDoseReminders.kt#L40)

**3. Tách thông tin đọc được khỏi thông tin còn thiếu trên đơn.** Một dòng ghi “sáng và tối” cho biết buổi dùng, nhưng chưa xác định được giờ phút cụ thể. Gemini nhận ảnh với schema chứa cả `timesPerDay`, `scheduleTimes`, `instruction` và `uncertainFields`. Mã kiểm tra định dạng giờ, ngày và xóa giá trị của trường được đánh dấu chưa chắc chắn. Biểu mẫu giữ nguyên phần hướng dẫn, cho người chăm sóc kiểm tra từng thuốc trước khi lưu. Phép thử riêng xác minh đơn thiếu dữ kiện không tự biến thành lịch hằng ngày lúc 08:00. [PrescriptionParser](../../app/src/main/java/com/example/mediremind/data/ai/PrescriptionParser.kt#L90) · [Kiểm thử biểu mẫu](../../app/src/test/java/com/example/mediremind/data/ai/MedicineFormPrefillTest.kt)

**4. Kiểm tra trùng hoạt chất và tương tác của thuốc phối hợp.** Đối chiếu bằng tên thương mại có thể bỏ sót hai sản phẩm chứa cùng hoạt chất. Nhóm chuyển danh sách đã xác nhận về tên hoạt chất chuẩn INN, xét phần giao giữa hai tập và tra quy tắc theo cặp đã sắp thứ tự. Thuật toán cũng xét các cặp bên trong thuốc phối hợp mới. Giao diện nêu rõ hoạt chất ngoài phạm vi dữ liệu. Phiên bản quy tắc đóng gói là `2026-12-16.1`. Dữ liệu này hỗ trợ việc đặt câu hỏi với bác sĩ, dược sĩ. [Thuật toán kiểm tra](../../app/src/main/java/com/example/mediremind/data/safety/DrugSafetyModels.kt#L168) · [Bộ quy tắc](../../app/src/main/java/com/example/mediremind/data/safety/DrugInteractionSeed.kt#L7)

**5. Đồng bộ hai chiều khi kết nối gián đoạn.** Ở chiều tải thuốc, một kết quả rỗng từ bộ nhớ đệm Firestore chưa đủ để xóa lịch đang lưu ở máy Bố/Mẹ. Ở chiều gửi nhật ký, ứng dụng lưu xác nhận vào Room rồi giữ `uploaded = false` tới khi Firestore xác nhận. Khóa tài liệu nhật ký được tính lại từ cùng ba trường khi gửi lại. Nhờ đó giao diện có thể nói rõ “đã lưu trên máy” trong thời gian máy Con cái còn chờ. [Bảo vệ lịch cục bộ](../../app/src/main/java/com/example/mediremind/data/remote/FirestoreRepository.kt#L304) · [Gửi nhật ký](../../app/src/main/java/com/example/mediremind/ui/viewmodel/HomeViewModel.kt#L107)

**6. Giữ hiệu lực của kết quả đối chiếu khi hai phiên cùng ghi.** Nếu hai phiên đọc cùng một tủ trống, mỗi lần kiểm tra riêng đều có thể bỏ qua thuốc mà phiên kia đang thêm. Nhóm gắn phiên bản vào tủ, đọc phiên bản cùng danh sách thuốc và kiểm tra lại trong giao dịch. Việc ghi thuốc và tăng phiên bản xảy ra trong cùng lần cam kết. Phiên gặp xung đột tải lại tủ, giữ dữ liệu nhập còn phù hợp và mở lại bước đối chiếu. Đợt thử sau khắc phục đã ghi nhận đường xử lý này cho cả trường hợp trùng thuốc và trường hợp có tương tác. [Giao dịch ghi tủ](../../app/src/main/java/com/example/mediremind/data/remote/FirestoreRepository.kt#L287) · [Kết quả thử ghi đồng thời](../../reports/kiem-thu-tu-thuoc-2026-12-16.md#L215)

**7. Tách lịch dự kiến khỏi bằng chứng đã uống.** Lịch tháng neo ở ngày 31 cần lùi về cuối tháng ngắn hơn rồi trở lại ngày neo khi tháng kế tiếp có đủ ngày. Tương tự, lịch năm phải xử lý ngày 29/2. `Recurrence` tính theo ngày bắt đầu gốc. `MedicationCalendar` ghép nhật ký với lịch theo ID thuốc từ xa và giờ, đồng thời xử lý thận trọng bản ghi cũ chỉ có định danh cục bộ. Người chăm sóc xem được kế hoạch tương lai mà vẫn phân biệt được liều đã có người xác nhận. [Recurrence](../../app/src/main/java/com/example/mediremind/data/repository/Recurrence.kt#L7) · [MedicationCalendar](../../app/src/main/java/com/example/mediremind/data/repository/MedicationCalendar.kt#L20)

### Hướng phát triển tương lai

| Nội dung | Bước phát triển và cách đánh giá |
|---|---|
| Ghép đôi trong gia đình | Bổ sung thời hạn và thao tác thu hồi mã, làm rõ quyền của từng người chăm sóc. Kiểm tra trên hai điện thoại độc lập, kể cả sau khi một bên bị thu hồi quyền. |
| Chất lượng dữ liệu tương tác | Phối hợp dược sĩ rà danh pháp, nguồn quy tắc, biến thể hoạt chất và dạng dùng. Mỗi lần đổi phiên bản cần tập ca dương tính, âm tính và thiếu dữ liệu có người chuyên môn duyệt. |
| Đơn có lịch phức tạp | Nghiên cứu biểu diễn thời gian kết thúc và lịch cách ngày bằng trường dữ liệu riêng. Đánh giá lại các đơn hiện chỉ giữ được mô tả ở phần hướng dẫn. |
| Khả năng sử dụng và triển khai | Tổ chức thử tác vụ với người cao tuổi ở các cỡ chữ, thiết bị và môi trường âm thanh khác nhau. Tách phép đo dùng Firestore Emulator khỏi phép đo qua mạng di động và Firestore thực tế. |
