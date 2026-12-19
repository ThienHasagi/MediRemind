# Phần 2 – Kết quả từng thành viên

Phần này đối chiếu phần việc của từng thành viên với [bảng đóng góp trên trang bìa](01_trang_bia_va_phan_1.md). Các kết quả định lượng lấy từ hồ sơ kiểm thử có sẵn. Trong các bảng ca kiểm thử, cột “kết quả mong đợi” mô tả tiêu chí nghiệm thu để nhóm có thể lặp lại trên thiết bị.

## 1. Hà Trường Thiện (B23DCVT404 – 80%)

Kiến trúc, cơ sở dữ liệu và tích hợp chiếm **18%**. Lịch lặp, báo thức, giọng nhắc và liều chờ chiếm **18%**. Phần quét và duyệt đơn chiếm **14%**, phần đối chiếu hoạt chất và tương tác chiếm **15%**. Ghép đôi, đồng bộ, nhật ký và giao dịch tủ chiếm **15%**. Hình 2.1–2.6 mô tả hoạt động theo từng chức năng. Hình 2.7–2.8 thể hiện thứ tự trao đổi giữa các thiết bị và Firestore.

### a. Mô tả chi tiết chức năng, luồng thực hiện và ràng buộc nghiệp vụ

#### a.1. Ghép đôi và thiết lập dữ liệu của từng vai trò

Bố/Mẹ chọn vai trò, ứng dụng sinh mã dạng `BA-xxxx`, tạo hồ sơ trên Firestore rồi lưu vai trò và mã vào DataStore. Người chăm sóc nhập mã nhìn thấy trên máy Bố/Mẹ và số điện thoại của chính mình. Ứng dụng chuẩn hóa mã, kiểm tra số, tìm tài liệu hồ sơ, cập nhật `emergencyPhone` rồi mới ghi vai trò Con cái trên thiết bị. Hai máy chia sẻ mã nhưng mỗi máy có bộ tùy chọn cục bộ riêng. [RoleSelectionViewModel](../../app/src/main/java/com/example/mediremind/ui/viewmodel/RoleSelectionViewModel.kt#L29) · [Tạo mã và lưu vai trò](../../app/src/main/java/com/example/mediremind/data/local/UserPreferences.kt#L65) · [Tạo và kết nối hồ sơ](../../app/src/main/java/com/example/mediremind/data/remote/FirestoreRepository.kt#L141)

```mermaid
%%{init: {"flowchart": {"nodeSpacing": 24, "rankSpacing": 24, "padding": 8}}}%%
flowchart LR
    subgraph P["Máy Bố/Mẹ"]
        direction TB
        P1(["Chọn vai trò Bố/Mẹ"]) --> P2["Tạo mã và ghi hồ sơ"]
        P2 --> P3{"Ghi thành công?"}
        P3 -->|Có| P4["Lưu vai trò và hiển thị mã"]
        P3 -->|Chưa| P5["Hiện lỗi, cho thử lại"]
    end
    subgraph C["Máy Con cái"]
        direction TB
        C1["Nhập mã và số của con"] --> C2{"Mã và số hợp lệ?"}
        C2 -->|Không| C3["Sửa thông tin"]
        C3 --> C1
        C2 -->|Có| C4["Cập nhật liên hệ trên máy chủ"]
        C4 --> C5(["Lưu vai trò và mở trang theo dõi"])
    end
    P -->|Chia sẻ mã| C
```

*Hình 2.1. Hoạt động ghép đôi hai thiết bị.*

**Ràng buộc.** Số điện thoại có 8–15 chữ số và có thể bắt đầu bằng dấu `+`. Mã được bỏ khoảng trắng ở hai đầu và chuyển thành chữ hoa. Nhánh ghép có thời gian chờ 20 giây. Mã là định danh để tìm hồ sơ gia đình. Phần triển khai hiện tại sinh ngẫu nhiên bốn chữ số trong khoảng 1000–9999 và ghi hồ sơ theo mã. Điểm này giới hạn khả năng dùng mã như một cơ chế xác minh danh tính. [Kiểm tra đầu vào](../../app/src/main/java/com/example/mediremind/ui/viewmodel/RoleSelectionViewModel.kt#L48)

#### a.2. Nhập tay hoặc quét ảnh rồi duyệt từng thuốc

Hai cách nhập gặp nhau tại `AddEditMedicineScreen`. Khi nhập tay, biểu mẫu có giá trị khởi đầu cho lịch hằng ngày và mốc 08:00. Khi mở từ ngày tương lai, ngày đang chọn được dùng làm ngày bắt đầu của bản nhập tay. Khi quét ảnh, biểu mẫu lấy dữ liệu đã chuẩn hóa của từng thuốc. Cách khởi tạo riêng này tránh việc giá trị mặc định bị hiểu là chỉ dẫn AI đã đọc được từ đơn. [MedicineFormPrefill](../../app/src/main/java/com/example/mediremind/data/ai/ParsedMedicineUiModel.kt#L41) · [Điều phối danh sách thuốc sau quét](../../app/src/main/java/com/example/mediremind/MainActivity.kt#L345)

```mermaid
%%{init: {"flowchart": {"nodeSpacing": 24, "rankSpacing": 24, "padding": 8}}}%%
flowchart LR
    subgraph I["Nhận dữ liệu"]
        direction TB
        A(["Bấm nút thêm"]) --> B{"Cách nhập?"}
        B -->|Tay| M["Mở biểu mẫu mới"]
        B -->|Ảnh| D["Chụp hoặc chọn ảnh"]
        D --> E{"Gemini đọc được?"}
        E -->|Có| F["Lấy danh sách thuốc"]
        E -->|Chưa| G["Thử lại hoặc nhập tay"]
        G --> D
        G --> M
    end
    subgraph R["Duyệt và lưu"]
        direction TB
        H["Đối chiếu với đơn gốc"] --> J["Sửa hoặc bổ sung trường thiếu"]
        J --> K["Đối chiếu hoạt chất và lưu"]
        K --> L{"Còn thuốc?"}
        L -->|Còn| H
        L -->|Hết| N(["Mở tủ thuốc"])
    end
    I -->|Từng biểu mẫu| R
```

*Hình 2.2. Hoạt động nhập thuốc và xử lý một đơn nhiều dòng.*

**Ràng buộc.** Form yêu cầu tên, liều, hướng dẫn và kiểu lặp hợp lệ. Thuốc có lịch cố định cần ngày bắt đầu hợp lệ và ít nhất một mốc giờ. Thuốc khi cần được lưu với nhãn “Khi cần”. Trường `timesPerDay` giúp người duyệt so số lần ghi trên đơn với số mốc đã chọn. Bước lưu kiểm tra có mốc đối với lịch cố định, còn việc xác minh các mốc có đúng ý nghĩa của đơn thuộc trách nhiệm người duyệt. [Kiểm tra biểu mẫu](../../app/src/main/java/com/example/mediremind/ui/screens/AddEditMedicineScreen.kt#L298)

**Ví dụ xử lý.** Với dòng chỉ ghi thời điểm theo buổi, parser giữ nội dung trong `instruction` và cho phép `scheduleTimes` rỗng. Nếu AI còn trả về một giá trị cho trường nằm trong `uncertainFields`, `normalized()` vẫn xóa giá trị đó. Tên thuốc, liều chưa rõ hoặc lịch ngoài các kiểu hỗ trợ phải được làm rõ từ đơn gốc hay người kê đơn trước khi hoàn thiện form. [Schema và chỉ dẫn trích xuất](../../app/src/main/java/com/example/mediremind/data/ai/PrescriptionParser.kt#L90) · [Kiểm tra trường chưa rõ](../../app/src/main/java/com/example/mediremind/data/ai/ParsedMedicineUiModel.kt#L16)

#### a.3. Đối chiếu hoạt chất và lưu tủ sau khi kiểm tra

`CaregiverDashboardViewModel` tạo bản nhập có ID, rồi yêu cầu `DrugSafetyService.prepare` chuẩn bị các hàng đối chiếu. Dữ liệu có thể đến từ hồ sơ đã xác nhận, gợi ý theo nhãn hoặc phần nhập của người dùng. Nút gợi ý AI có mặt khi cần thêm thông tin. Kết quả hiển thị ở bước này là đầu vào cho người duyệt. Phép so sánh tương tác thực tế chạy cục bộ trên danh sách hoạt chất đã đối chiếu. [Chuẩn bị hồ sơ hoạt chất](../../app/src/main/java/com/example/mediremind/data/safety/DrugSafetyService.kt#L35) · [Gợi ý hoạt chất](../../app/src/main/java/com/example/mediremind/data/ai/IngredientNormalizer.kt#L13)

```mermaid
%%{init: {"flowchart": {"nodeSpacing": 24, "rankSpacing": 24, "padding": 8}}}%%
flowchart LR
    subgraph R["Đối chiếu"]
        direction TB
        A(["Kiểm tra và lưu"]) --> B["Xác nhận danh sách hoạt chất"]
        B --> C["Đọc tủ đã đồng bộ"]
        C --> D{"Tủ còn khớp?"}
        D -->|Đã đổi| B
        D -->|Khớp| E["Tìm cặp tương tác và trùng"]
        E --> F{"Cần xem báo cáo?"}
        F -->|Có| G["Đọc, đối chiếu hoặc hỏi bác sĩ"]
        F -->|Không| H["Đủ điều kiện ghi"]
        G -->|Cần sửa| B
        G -->|Đủ điều kiện| H
        G -->|Dừng| T(["Quay lại"])
    end
    subgraph W["Ghi tủ"]
        direction TB
        I["Mở giao dịch"] --> J{"Phiên bản khớp?"}
        J -->|Có| K["Ghi thuốc và tăng phiên bản"]
        K --> L(["Xác nhận đã lưu"])
        J -->|Không| M["Tải tủ mới, giữ bản nhập"]
    end
    R -->|Kết quả hợp lệ| W
    W -.->|Khi xung đột| R
```

*Hình 2.3. Hoạt động đối chiếu an toàn và điều kiện ghi tủ.*

**Ràng buộc.** Nếu có trùng hoạt chất, người dùng phải tích đã đọc cảnh báo. Nếu có tương tác mức `MAJOR`, luồng yêu cầu xem tới cuối, tích “Tôi đã tham khảo ý kiến bác sĩ” và chờ ít nhất 6 giây kể từ khi hiện cảnh báo. Điều kiện lưu được kiểm tra cả ở giao diện và ở ViewModel. Hoạt chất ngoài phạm vi quy tắc tạo thông báo thiếu dữ liệu. Việc ghi thành công chỉ xác nhận thông tin đã vào tủ. [Điều kiện lưu của SafetyReport](../../app/src/main/java/com/example/mediremind/data/safety/DrugSafetyModels.kt#L134) · [MedicineSafetyDialog](../../app/src/main/java/com/example/mediremind/ui/screens/MedicineSafetyDialog.kt#L159)

#### a.4. Tính lịch, phát nhắc và phục hồi sau sự kiện hệ thống

Khi thuốc từ xa được ánh xạ vào Room, `MedicineRepository` hủy những đăng ký có ID lịch đã mất rồi yêu cầu lập lại lịch. `AndroidAlarmScheduler` xét kiểu lặp và nhật ký để tìm lượt còn hiệu lực. Với mốc 08:00, nếu ứng dụng lập lịch trước 07:30 và có quyền cần thiết, Android nhận hai đăng ký, một lúc 07:30 và một lúc 08:00. Nếu mở ứng dụng lúc 07:45, mốc âm thanh nhắc trước đã qua. Giao diện vẫn có thể thể hiện rằng thuốc sắp đến lịch. [Đồng bộ và thay lịch](../../app/src/main/java/com/example/mediremind/data/repository/MedicineRepository.kt#L151) · [PreDoseReminder](../../app/src/main/java/com/example/mediremind/alarm/PreDoseReminder.kt#L8)

```mermaid
%%{init: {"flowchart": {"nodeSpacing": 24, "rankSpacing": 24, "padding": 8}}}%%
flowchart LR
    subgraph Plan["Lập lại lịch"]
        direction TB
        A(["Lịch đổi hoặc máy khởi động lại"]) --> B["Đọc Room và nhật ký"]
        B --> C{"Có lượt cố định?"}
        C -->|Không| D["Hủy đăng ký cũ"]
        C -->|Có| E{"Đủ quyền?"}
        E -->|Chưa| F["Kiểm tra quyền báo thức"]
        F --> B
        E -->|Có| G["Đặt mốc đến giờ và mốc nhắc trước còn kịp"]
    end
    subgraph Play["Xử lý sự kiện"]
        direction TB
        H["AlarmReceiver nhận sự kiện"] --> I{"Lượt còn hiệu lực?"}
        I -->|Không| J(["Bỏ qua âm thanh cũ"])
        I -->|Có| K["Phát nhắc trước hoặc chuông đến giờ"]
        H --> L["Cập nhật lượt chờ và đăng ký lượt kế khi đến hạn"]
    end
    Plan -->|Android phát sự kiện| Play
```

*Hình 2.4. Hoạt động lập lịch và kiểm tra lại trước khi phát. Receiver còn khởi chạy công việc cập nhật lịch bất đồng bộ.*

**Ràng buộc.** Thuốc `AS_NEEDED` không phát báo thức cố định. Khi thiết bị tắt, chuông không thể phát. Khi khởi động lại, `BootReceiver` đọc lịch trên máy để đặt lượt tiếp theo. `PendingDoseReminders.refresh` dò các lượt đã đến hạn từ mốc kiểm tra lưu trên máy và loại các lượt đã xác nhận. Lần đầu dùng cơ chế này, mốc kiểm tra mặc định ở ngày hiện tại. Khi Bố/Mẹ mở thông báo của liều thực, ứng dụng đưa người dùng vào màn xác nhận trong app. [BootReceiver](../../app/src/main/java/com/example/mediremind/receiver/BootReceiver.kt#L11) · [PendingDoseReminders](../../app/src/main/java/com/example/mediremind/alarm/PendingDoseReminders.kt#L40) · [Điểm vào từ thông báo](../../app/src/main/java/com/example/mediremind/ui/screens/AlarmAlertActivity.kt#L59)

#### a.5. Xác nhận một liều và gửi nhật ký sang máy Con cái

Trên thẻ liều hôm nay, `HomeViewModel` cho phản hồi giao diện ngay, chặn bấm lặp trong lúc đang ghi và chuyển phần ghi Room sang luồng I/O. Với liều cũ trong cảnh báo, `MissedDoseOverlay` truyền ngày của **chính lượt đến hạn**. Ngày này có thể khác ngày Bố/Mẹ mở ứng dụng. Thời điểm bấm xác nhận vẫn được lưu riêng bằng `takenTimestamp`. [Xác nhận ở trang chính](../../app/src/main/java/com/example/mediremind/ui/viewmodel/HomeViewModel.kt#L90) · [Xác nhận lượt cụ thể](../../app/src/main/java/com/example/mediremind/ui/screens/MissedDoseOverlay.kt#L74)

```mermaid
%%{init: {"flowchart": {"nodeSpacing": 24, "rankSpacing": 24, "padding": 8}}}%%
flowchart LR
    subgraph Loc["Ghi trên máy Bố/Mẹ"]
        direction TB
        A(["Bấm xác nhận đúng liều"]) --> B["Đọc theo lịch và ngày"]
        B --> C{"Đã có xác nhận?"}
        C -->|Rồi| D(["Giữ lần xác nhận trước"])
        C -->|Chưa| E["Lưu Room, uploaded bằng false"]
    end
    subgraph Net["Gửi nhật ký"]
        direction TB
        F["Gửi với ID của cùng lượt"] --> G{"Kết quả ghi?"}
        G -->|Đang chờ| H["Giữ bản cục bộ"]
        H --> G
        G -->|Lỗi| I["Báo lỗi, cho thử lại"]
        I --> F
        G -->|Thành công| J["So thời điểm và đánh dấu đã gửi"]
        J --> K(["Hoàn tất lượt"])
    end
    Loc -->|Nhật ký chờ gửi| Net
```

*Hình 2.5. Hoạt động ghi nhận và gửi nhật ký. Máy Con cái nhận thay đổi qua listener của Firestore.*

**Ràng buộc.** Khóa duy nhất `(scheduleId, dateEpochDay)` và phương thức Room có `@Transaction` bảo vệ lần xác nhận trùng. Truy vấn chờ gửi lấy nhật ký đã uống, chưa tải lên và còn gắn với lịch hoạt động. Chỉ khi tác vụ Firestore thành công mới đánh dấu `uploaded`. Câu lệnh cập nhật so cả `takenTimestamp` để một xác nhận muộn không đánh dấu nhầm phiên bản dữ liệu. [DoseLogDao](../../app/src/main/java/com/example/mediremind/data/local/DoseLogDao.kt#L24) · [Xử lý kết quả gửi](../../app/src/main/java/com/example/mediremind/ui/viewmodel/HomeViewModel.kt#L107)

#### a.6. Hiển thị lịch sử, lịch hôm nay và ngày tương lai

`CaregiverDashboardViewModel` dùng ngày đang chọn để quyết định nguồn hiển thị. Quá khứ lấy các lần ghi nhận đã có. Hôm nay kết hợp nhật ký và các mốc còn chờ xác nhận. Ngày tương lai lấy danh sách thuốc hiện hành, kiểu lặp và ngày bắt đầu để suy ra lịch dự kiến. Qua đó, người con có thể mở cùng một trang mà vẫn phân biệt được “dự kiến uống” với “đã ghi nhận”. [Tổng hợp trạng thái theo ngày](../../app/src/main/java/com/example/mediremind/ui/viewmodel/CaregiverDashboardViewModel.kt#L88)

```mermaid
flowchart TD
    A(["Con cái chọn ngày"]) --> B{"Ngày được chọn"}
    B -->|Quá khứ| C["Đọc nhật ký đã ghi của ngày"]
    B -->|Hôm nay| D["Tính các mốc và đọc nhật ký của ngày"]
    B -->|Tương lai| E["Tính lịch dự kiến từ tủ hiện tại"]
    D --> F["Ghép theo ID thuốc và giờ, xử lý nhật ký cũ"]
    F --> G["Hiện lần đã xác nhận và mốc chưa ghi nhận"]
    C --> H(["Hiện lịch sử"])
    E --> I(["Hiện lịch dự kiến"])
```

*Hình 2.6. Hoạt động chọn nguồn dữ liệu cho lịch theo ngày.*

**Ràng buộc.** `Recurrence.isDue` tính lịch tuần theo ngày bắt đầu, lịch tháng/năm theo mốc gốc để không trôi lịch sau tháng ngắn. `MedicationCalendar.doseLogsBySchedule` ưu tiên `remoteMedicineId` kết hợp giờ. Với nhật ký cũ thiếu ID từ xa, thuốc chỉ được ghép vào lịch khi tên, giờ và liều nếu có xác định được duy nhất một ứng viên. Nếu có nhiều khả năng, nhật ký giữ khóa riêng. [MedicationCalendar](../../app/src/main/java/com/example/mediremind/data/repository/MedicationCalendar.kt#L36) · [Ca cuối tháng và năm nhuận](../../app/src/test/java/com/example/mediremind/data/repository/RecurrenceTest.kt)

### b. Thiết kế giao diện của các chức năng lõi

| Giao diện | Ghi chú |
|---|---|
| Chọn vai trò và thẻ mã trên máy Bố/Mẹ | Hai nút lớn biểu thị người đang cầm máy. Mã còn xem lại được trên trang lịch. Hộp ghép đôi của Con cái yêu cầu cả mã và số để Bố/Mẹ có thể liên lạc. |
| Chụp đơn và biểu mẫu thuốc | Camera, thư viện và nút trở lại nhập tay cùng phục vụ một tác vụ. Biểu mẫu có nhắc đối chiếu đơn gốc, số thuốc còn lại và gợi ý riêng cho trường chưa đọc rõ. |
| Đối chiếu hoạt chất và báo cáo | Người duyệt nhìn thấy tên thuốc, danh sách hoạt chất, cặp liên quan, nguồn hướng dẫn khi có và lựa chọn quay lại. Mức nghiêm trọng dùng một bước xác nhận có chủ ý. |
| Lịch Bố/Mẹ và lớp cảnh báo liều chưa xác nhận | Thẻ hiển thị tên, liều, cách dùng và trạng thái bằng chữ. Mỗi dòng cảnh báo có ngày giờ của chính liều và một nút xác nhận riêng. Nút đóng giữ nguyên trạng thái chưa xác nhận. |
| Tủ thuốc, lịch và nhật ký Con cái | Hai thẻ điều hướng tách việc quản lý thuốc khỏi việc theo dõi ngày. Có nút quay về hôm nay và nhãn “LỊCH DỰ KIẾN” ở ngày tương lai. |

Các ảnh dành cho những màn này được bố trí theo cùng hành trình ở [Giới thiệu chi tiết sản phẩm](03_san_pham_huong_dan_va_khuyen_cao_y_te.md). Điểm nối giữa giao diện và nghiệp vụ được thể hiện tại [MainActivity](../../app/src/main/java/com/example/mediremind/MainActivity.kt#L238), [ElderlyHomeScreen](../../app/src/main/java/com/example/mediremind/ui/screens/ElderlyHomeScreen.kt#L145) và [CaregiverDashboardScreen](../../app/src/main/java/com/example/mediremind/ui/screens/CaregiverDashboardScreen.kt#L148).

### c. Giải pháp kỹ thuật, vấn đề mới, nguyên nhân và cách giải quyết

#### Nhất quán giữa hai thiết bị

`MedicineRepository.syncRemoteMedicines` đổi tài liệu Firestore thành thuốc và danh sách giờ trong Room. `MedicineDao.replaceRemoteMedicines` giữ ID cục bộ cho thuốc có cùng `remoteId`, so tập giờ thực tế rồi mới thay lịch. Nhờ đó cập nhật tên hoặc hướng dẫn không tự tạo ID lịch mới khi các giờ còn nguyên. Khi số giờ thay đổi, repository so các ID trước và sau giao dịch để hủy báo thức của lịch đã bỏ. [MedicineDao](../../app/src/main/java/com/example/mediremind/data/local/MedicineDao.kt#L100) · [MedicineRepository](../../app/src/main/java/com/example/mediremind/data/repository/MedicineRepository.kt#L151)

```mermaid
sequenceDiagram
    actor C as Con cái
    participant F as Firestore
    participant P as Ứng dụng Bố Mẹ
    participant R as Room trên máy Bố Mẹ
    actor E as Người cao tuổi
    C->>F: Ghi thuốc đã duyệt và phiên bản mới
    F-->>P: Snapshot của thuốc theo mã ghép
    P->>R: Cập nhật thuốc và lịch
    P->>P: Hủy mốc cũ và đăng ký báo thức mới
    E->>P: Xác nhận một liều sau khi uống
    P->>R: Ghi nhật ký theo lịch và ngày
    P->>F: Gửi cùng ID nhật ký khi kết nối cho phép
    F-->>P: Xác nhận ghi
    P->>R: Đánh dấu lượt đã tải lên
    F-->>C: Listener nhật ký hiển thị sự kiện
```

*Hình 2.7. Trao đổi từ tủ thuốc đến nhật ký. Thông báo cho hai thiết bị sau khi Firestore ghi là các phản hồi bất đồng bộ.*

#### Tình huống hai người cùng thay đổi tủ

Giả sử tủ đang ở phiên bản 7. Hai phiên A, B đọc cùng trạng thái và đều hoàn thành bước đối chiếu. Nếu mỗi phiên chỉ ghi một tài liệu thuốc, hai phép ghi có thể cùng thành công mặc dù không phiên nào xét thuốc của phiên kia. `saveReviewedMedicine` chuyển `expectedRevision` vào giao dịch. `changeCabinet` đọc tài liệu phiên bản ngay trong giao dịch, so sánh, ghi thuốc và tăng phiên bản. Xung đột nghiệp vụ trả kết quả rỗng cho ViewModel để tải tủ mới. [FirestoreRepository.changeCabinet](../../app/src/main/java/com/example/mediremind/data/remote/FirestoreRepository.kt#L287) · [Xử lý ở ViewModel](../../app/src/main/java/com/example/mediremind/ui/viewmodel/CaregiverDashboardViewModel.kt#L353)

```mermaid
sequenceDiagram
    participant A as Phiên A
    participant S as Firestore
    participant B as Phiên B
    S-->>A: Danh sách thuốc và phiên bản 7
    S-->>B: Danh sách thuốc và phiên bản 7
    A->>S: Ghi thuốc A nếu phiên bản bằng 7
    S-->>A: Cam kết thuốc A và phiên bản 8
    B->>S: Ghi thuốc B nếu phiên bản bằng 7
    S-->>B: Phiên bản không còn khớp
    B->>S: Đọc lại tủ đã xác nhận
    S-->>B: Danh sách có thuốc A và phiên bản 8
    B->>B: Đối chiếu lại trước quyết định lưu
```

*Hình 2.8. Một thứ tự ghi có thể xảy ra giữa hai phiên. Số 7 và 8 dùng để minh họa giá trị phiên bản.*

#### Phân tích theo từng vấn đề

| Vấn đề mới hoặc khó | Nguyên nhân | Cách đã giải quyết trong mã và dấu hiệu kiểm tra |
|---|---|---|
| Nhận tủ rỗng khi vừa mở máy Bố/Mẹ | Firestore có thể trả dữ liệu từ bộ nhớ đệm trước khi có dữ liệu từ máy chủ. Một kết quả rỗng ở thời điểm này chưa chứng minh con đã xóa toàn bộ tủ. | `observeMedicines(protectLocalData = true)` lọc snapshot rỗng từ cache trước bước thay dữ liệu Room. Trên máy Con cái, `confirmedMedicinesFor` kiểm tra mã ghép, cờ cache và các lượt ghi còn chờ khi cần dùng snapshot để xét an toàn. [FirestoreRepository](../../app/src/main/java/com/example/mediremind/data/remote/FirestoreRepository.kt#L304) |
| Ảnh lớn, sai chiều hoặc có dòng chữ mờ | Ảnh điện thoại có thể có hướng lưu khác hướng đọc. Một chuỗi hợp lệ về cú pháp vẫn có thể chứa giờ hay liều đoán sai. | Màn camera giới hạn kích thước giải mã, xử lý hướng EXIF trên nhánh Android cũ, rồi dùng `PrescriptionParser` với schema JSON. Giờ được phân tích bằng `LocalTime`, ngày được kiểm tra bằng `LocalDate`. Trường không chắc chắn được xóa trước khi điền form. [Xử lý ảnh](../../app/src/main/java/com/example/mediremind/ui/screens/CameraCaptureScreen.kt#L435) · [Ca quét đơn nhiều thuốc](../../app/src/androidTest/java/com/example/mediremind/PrescriptionScanInstrumentation.kt#L47) |
| Nhầm tên thương mại với hoạt chất hoặc chỉ nhận một phần thuốc phối hợp | Một thuốc có thể có nhiều hoạt chất. Tên thương mại có biến thể, tên đồng nghĩa và cách ghi hàm lượng khác nhau. | `InnNames` chuẩn hóa tên, xử lý bí danh và danh sách nhiều thành phần. `IngredientNormalizer` chỉ lấy gợi ý AI đủ điều kiện `RESOLVED`. Người duyệt đối chiếu lại. `DrugSafetyChecker` tìm hoạt chất trùng, tra cặp theo hai chiều, kiểm tra cả thành phần bên trong thuốc mới và giữ danh sách ngoài phạm vi quy tắc. [InnNames và DrugSafetyChecker](../../app/src/main/java/com/example/mediremind/data/safety/DrugSafetyModels.kt) · [DrugSafetyCheckerTest](../../app/src/test/java/com/example/mediremind/data/safety/DrugSafetyCheckerTest.kt) |
| Cảnh báo đúng nhưng thao tác lưu xảy ra quá sớm hoặc khi tủ đã đổi | Điều kiện hiển thị và trạng thái dữ liệu có thể đổi trong lúc người dùng đang đọc. Kết quả kiểm tra gắn với một danh sách thuốc cụ thể. | `SafetyReport.canSave` kiểm tra điều kiện xác nhận. ViewModel kiểm tra lại tủ đã được máy chủ xác nhận. Khi tới bước cam kết, giao dịch so phiên bản thêm một lần. Nếu việc ghi kéo dài, giao diện khóa gửi lại và tiếp tục chờ kết quả của cùng tác vụ. [Đọc tủ trước khi ghi](../../app/src/main/java/com/example/mediremind/ui/viewmodel/CaregiverDashboardViewModel.kt#L316) · [Kiểm thử ghi cạnh tranh](../../app/src/androidTest/java/com/example/mediremind/CabinetSaveSmokeTest.kt#L176) |
| Chuông và lời nhắc có thể chồng nhau hoặc phát lại sau khi người dùng đã uống | Hai mốc của nhiều thuốc có thể gần nhau. Broadcast phản ánh lịch tại lúc đặt, trong khi người dùng có thể đã xác nhận hoặc xóa lịch. | `AndroidAlarmScheduler` phân biệt hành động bằng URI và ID lịch, dùng `setAlarmClock`. `MedicineReminderService` ưu tiên báo thức đến hạn, đọc lại lịch và nhật ký, chống lặp bằng `PreReminderLedger`. Nhắc trước dùng hai nhịp rung, tiếng ting rồi giọng đọc. Lượt đến giờ phát chuông khoảng 4 giây trước lời nhắc khi đủ điều kiện. [Đăng ký mốc](../../app/src/main/java/com/example/mediremind/alarm/AndroidAlarmScheduler.kt#L131) · [Kiểm tra lượt và phát âm thanh](../../app/src/main/java/com/example/mediremind/alarm/MedicineReminderService.kt#L107) |
| Không có giọng Việt phù hợp hoặc hướng dẫn quá dài để đọc | Khả năng giọng nói phụ thuộc máy và gói ngôn ngữ. Cắt ngắn tùy ý có thể làm mất ý nghĩa của hướng dẫn. | `VietnameseSpeech` lọc giọng Google tiếng Việt theo các ID giọng được hỗ trợ và ưu tiên giọng ngoại tuyến đã cài. `doseDetailsForSpeech` đọc trọn chỉ dẫn ngắn hoặc mời xem lưu ý trong ứng dụng nếu dài. Thẻ nghe thử hiển thị cách tải giọng và chỉnh âm lượng Báo thức. [VietnameseSpeech](../../app/src/main/java/com/example/mediremind/alarm/VietnameseSpeech.kt#L24) · [Tạo câu nhắc](../../app/src/main/java/com/example/mediremind/alarm/PreDoseReminder.kt#L31) |
| Qua ngày khi liều còn chờ hoặc khi có hai thuốc cùng tên | Ngày bấm xác nhận có thể muộn hơn ngày của lịch. Tên và giờ có thể trùng giữa hai tài liệu thuốc khác nhau. | `PendingDoseReminders` lưu dấu theo `scheduleId` và thời điểm đến hạn. Nhật ký ghi tách ngày của liều và thời điểm thực hiện. `MedicationCalendar` ưu tiên ID thuốc từ xa, chỉ dùng phương án ghép bản ghi cũ khi kết quả duy nhất. [Lưu từng lượt chờ](../../app/src/main/java/com/example/mediremind/alarm/PendingDoseReminders.kt#L31) · [Ca nhật ký cũ và trùng tên](../../app/src/test/java/com/example/mediremind/data/repository/MedicationCalendarTest.kt#L48) |

#### Minh chứng tích hợp và giới hạn của kết quả

| Minh chứng | Kết quả được ghi nhận | Ý nghĩa đối với nghiệm thu |
|---|---|---|
| Unit test bản debug | Báo cáo Gradle lưu tại workspace ghi **85 ca, 0 thất bại, 0 lỗi, 0 bỏ qua**. Bộ mã kiểm thử bao gồm tính lịch, lời nhắc, điền form AI, trạng thái snapshot, lịch theo ngày và quy tắc an toàn. | Là kết quả của một lần chạy đã lưu. Khả năng đọc của người cao tuổi và âm thanh thực tế cần được kiểm tra riêng trên điện thoại. [Báo cáo Gradle](../../app/build/reports/tests/testDebugUnitTest/index.html) · [Mã unit test](../../app/src/test/java/com/example/mediremind) |
| Ghi tủ sau khắc phục | Trên POCO X7 Pro kết nối Firestore Emulator qua USB, báo cáo ghi **77/77** lượt lưu thành công ở các cỡ tủ được thử. P95 từ bấm kiểm tra đến xác nhận ghi của **70 lượt ấm** là **262,2 ms**. | Phạm vi phép đo là cấu hình thử này. Giá trị P95 trước sửa là 175,0 ms. Giao dịch kiểm tra phiên bản có thêm chi phí đọc và ghi, đổi lại phát hiện được tủ đã thay đổi. [Bảng trước và sau sửa](../../reports/kiem-thu-tu-thuoc-2026-12-16.md#L221) |
| Hai vai trò | Hai APK QA trên cùng POCO đã trao đổi qua Emulator. Trong ca đo sau sửa, từ lúc máy chủ xác nhận ghi đến khi Room bên Bố/Mẹ nhận thuốc là **54,5 ms**. Đã kiểm tra hai mốc giờ uống và hai mốc nhắc trước. | Phép đo này kết thúc ở bước đăng ký alarm. Kết quả dùng hai điện thoại vật lý, mạng di động và Firestore thật là ba điều kiện cần kiểm chứng thêm. [Minh chứng đồng bộ](../../reports/kiem-thu-tu-thuoc-2026-12-16.md#L217) |
| Đối chiếu thuốc | Trong **38 lượt** thử sau khắc phục, cả **28/28** lượt có tương tác tham chiếu và **4/4** lượt trùng được phát hiện. Các ca ghi đồng thời và xác nhận ghi đến muộn có log riêng. | Các số đếm mô tả tập ca đã chọn. Việc đánh giá độ bao phủ và hiệu quả lâm sàng cần dữ liệu và quy trình chuyên môn khác. [Kết quả đối chiếu](../../reports/kiem-thu-tu-thuoc-2026-12-16.md#L218) |

### d. Các nội dung có thể phát triển tiếp

Ưu tiên kỹ thuật là kiểm thử đầy đủ quy tắc ghi tài liệu phiên bản trên Firestore triển khai thực tế, sau đó thử tắt mạng, khóa màn hình và khởi động lại trên hai điện thoại độc lập. Về nghiệp vụ, nhóm có thể bổ sung thu hồi quyền ghép đôi và ngày kết thúc liệu trình, đồng thời xây dựng quy trình dược sĩ duyệt các lần cập nhật quy tắc. Những thay đổi này cần giữ được sự phân biệt giữa lịch dự kiến, lời nhắc đã phát và liều người dùng thực sự xác nhận.

## 2. Phạm Đức Thành (B23DCDT242 – 10%)

### a. Mô tả chi tiết chức năng, luồng thực hiện và ràng buộc

Phần việc chung là khảo sát ứng dụng cùng lĩnh vực **(3%)**. Kết quả nằm ở bảng đối chiếu Medisafe và MyTherapy trong Phần 1.a. Phần việc cá nhân gồm giao diện cài đặt liên hệ, xác nhận đổi vai trò **(4%)** và các ca kiểm thử chức năng liên quan **(3%)**. Trên máy Con cái, người dùng mở biểu tượng cài đặt, sửa đúng trường số, lưu và đọc phản hồi. Khi chọn đổi vai trò, người dùng quyết định trong hộp xác nhận. Số Bố/Mẹ phục vụ gọi từ máy Con cái. Số của Con cái được chia sẻ về hồ sơ để Bố/Mẹ gọi lại. [CaregiverSettingsScreen](../../app/src/main/java/com/example/mediremind/ui/screens/CaregiverSettingsScreen.kt#L53) · [Callback lưu liên hệ](../../app/src/main/java/com/example/mediremind/MainActivity.kt#L320)

### b. Thiết kế giao diện

| Giao diện | Ghi chú |
|---|---|
| Hai trường điện thoại trong **Cài đặt máy Con cái** | Tên trường và nút lưu riêng giúp xác định số của ai đang được sửa. Có phản hồi “Đang lưu…” và kết quả sau tác vụ. |
| **Gọi nhanh cho Bố/Mẹ** và **Hủy ghép đôi / Đổi vai trò** | Nếu thiếu số Bố/Mẹ, nút gọi dẫn tới cài đặt. Hộp đổi vai trò nêu rõ thay đổi áp dụng trên thiết bị hiện tại và có lựa chọn hủy. |

### c. Giải pháp kỹ thuật, điểm khó và kiểm thử chức năng

Hai số nhìn tương tự nhưng có nơi lưu khác nhau. Màn hình kiểm tra số sau khi loại khoảng trắng. Callback của `MainActivity` lưu số Bố/Mẹ vào DataStore trên máy Con cái. Với số của Con cái, callback cập nhật hồ sơ Firestore trước rồi lưu giá trị vào tùy chọn thiết bị. Khi thực hiện cuộc gọi, Activity kiểm tra số, xin quyền `CALL_PHONE` nếu cần và gọi qua `Intent.ACTION_CALL`. Phần liên quan đến giao thức ghép và đồng bộ dữ liệu thuộc phạm vi tích hợp của Hà Trường Thiện. [Kiểm tra số](../../app/src/main/java/com/example/mediremind/ui/screens/CaregiverSettingsScreen.kt#L69) · [Xử lý quyền và cuộc gọi](../../app/src/main/java/com/example/mediremind/MainActivity.kt#L169)

| Ca kiểm thử chức năng | Kết quả mong đợi |
|---|---|
| Nhập số quá ngắn rồi bấm lưu | Có thông báo về 8–15 chữ số. Người dùng còn ở màn cài đặt để sửa. |
| Lưu riêng số Bố/Mẹ, sau đó mở lại cài đặt | Số Bố/Mẹ hiện lại từ thiết bị. Trường số của Con cái giữ giá trị riêng. |
| Gọi khi chưa có số hoặc từ chối quyền Điện thoại | Thiếu số Bố/Mẹ dẫn tới cài đặt. Khi từ chối quyền, ứng dụng cho biết cách kiểm tra quyền. |
| Chọn hủy trong hộp đổi vai trò, sau đó thử xác nhận trong một phiên thử riêng | Lần hủy giữ màn cài đặt. Lần xác nhận xóa tùy chọn vai trò/mã trên máy Con cái rồi trở về chọn vai trò. |

### d. Các nội dung có thể phát triển tiếp

Mở rộng bảng kiểm cho thiết bị hai SIM, thiết bị thiếu khả năng gọi và trường hợp quyền bị thu hồi giữa hai lần dùng. Trong khảo sát thị trường, có thể bổ sung thử tác vụ trực tiếp trên cùng phiên bản Android để tách hành vi quan sát được khỏi thông tin do nhà cung cấp công bố.

## 3. Phùng Như Ý (B23DCDT299 – 10%)

### a. Mô tả chi tiết chức năng, luồng thực hiện và ràng buộc

Phần việc chung gồm dữ liệu thuốc và đơn mô phỏng **(3%)**, tổng hợp ảnh và hướng dẫn hai vai trò **(2%)**. Phần việc cá nhân gồm thẻ mã, trạng thái rỗng và trình bày phụ trợ **(3%)**, kiểm thử khả năng đọc, nhãn nút và phản hồi **(2%)**. Hành trình cần minh họa bắt đầu khi Bố/Mẹ vừa có mã nhưng chưa nhận thuốc. Sau khi Con cái lưu thuốc, người đọc phải nhận ra tên thuốc, lịch, nút xác nhận và dấu hiệu thao tác đã được ghi nhận.

### b. Thiết kế giao diện

| Giao diện | Ghi chú |
|---|---|
| Thẻ mã ghép và lịch trống | Thẻ giữ mã ở vị trí có thể xem lại. Trạng thái rỗng giải thích hôm nay chưa có lịch. Trên máy Con cái, tủ trống có hướng dẫn bấm nút thêm. |
| Thẻ thuốc trước và sau khi uống | Ảnh dùng cùng dữ liệu mẫu. Trước xác nhận thấy tên, liều và nút hành động. Sau xác nhận có chữ “Đã uống” và thời điểm. Tiêu chí khi in đen trắng là vẫn phân biệt được hai trạng thái qua nhãn chữ. |

### c. Giải pháp trình bày, dữ liệu và kiểm thử giao diện

`PairCodeCard` và `EmptyMedicineMessage` thuộc `ElderlyHomeScreen.kt`. `EmptyMedicineCabinetMessage` thuộc `CaregiverDashboardScreen.kt`. Khó khăn ở đây là ảnh hai máy có thể cùng trống vì các lý do khác nhau. Chú thích ảnh phải ghi rõ vai trò, ngày đang xem và hành động tiếp theo. Bộ mẫu dưới đây chỉ phục vụ kiểm tra giao diện và dữ liệu nhập. [Thẻ mã và thông điệp rỗng](../../app/src/main/java/com/example/mediremind/ui/screens/ElderlyHomeScreen.kt#L415) · [Tủ rỗng bên Con cái](../../app/src/main/java/com/example/mediremind/ui/screens/CaregiverDashboardScreen.kt#L574)

| Dữ liệu hoặc tình huống mô phỏng | Chi tiết cần quan sát khi nghiệm thu |
|---|---|
| Tủ rỗng, sau đó có một thuốc mẫu tên dài | Mã vẫn đọc được. Khi có dữ liệu, tên, liều, hướng dẫn và nút xác nhận có thể đọc được cả khi tăng cỡ chữ. |
| Một ảnh đơn nhiều thuốc, một dòng chỉ ghi “sáng” | Biểu mẫu ghi còn thuốc tiếp theo. Dòng thiếu giờ cần được bổ sung theo đơn hoặc hướng dẫn chuyên môn. Ảnh chụp phải cho thấy cả phần thiếu. |
| Ảnh mờ hoặc thuốc ghi “khi cần” | Có cách quay lại nhập tay khi quét lỗi. Thuốc khi cần hiển thị ở nhóm riêng. |
| Hai ảnh cùng một liều trước và sau khi xác nhận | Dấu hiệu ghi nhận gồm nhãn và thời điểm. Số liên hệ, danh tính người bệnh và khóa dịch vụ không xuất hiện trong ảnh minh họa. |

### d. Các nội dung có thể phát triển tiếp

Thử hướng dẫn với người cao tuổi ở các mức cỡ chữ khác nhau. Ghi lại bước người dùng phải nhờ trợ giúp và nhãn dễ hiểu sai, sau đó chỉnh riêng từng chú thích hoặc thành phần giao diện. Bộ dữ liệu mẫu và thứ tự ảnh cần được giữ ổn định giữa các lần thử để nhận biết tác động của thay đổi.
