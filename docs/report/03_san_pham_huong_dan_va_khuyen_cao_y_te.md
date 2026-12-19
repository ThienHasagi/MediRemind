# Giới thiệu sản phẩm, hướng dẫn sử dụng và khuyến cáo an toàn y tế

## 1. Giới thiệu chi tiết sản phẩm

**MediRemind** là ứng dụng Android hỗ trợ gia đình chuyển thông tin trên đơn thuốc thành lịch nhắc và theo dõi các lần người dùng xác nhận đã uống. Tên hiển thị của bản ứng dụng thông thường là **Nhắc thuốc**. Bản **1.0** yêu cầu Android 8.0 (API 26) trở lên. Người cao tuổi thao tác trên máy **Bố/Mẹ**. Người quản lý tủ thuốc và theo dõi từ xa thao tác trên máy **Con cái**. Hai vai trò được liên kết bằng mã ghép do ứng dụng tạo. [Tên ứng dụng](../../app/src/main/res/values/strings.xml) · [Cấu hình phiên bản và SDK](../../app/build.gradle.kts#L23) · [Android 8.0 và API 26](https://developer.android.com/about/versions/oreo/android-8.0)

Một vòng sử dụng hoàn chỉnh bắt đầu khi người chăm sóc thêm thuốc theo đơn gốc. Sau bước đối chiếu, thuốc xuất hiện trong tủ và các mốc giờ được chuyển về thiết bị Bố/Mẹ. Khi đến giờ, người cao tuổi mở ứng dụng, đọc đúng tên và liều rồi xác nhận **sau khi thực sự uống**. Người chăm sóc có thể xem lần xác nhận theo ngày. Mỗi thuốc trên một đơn nhiều dòng được duyệt riêng, nên gia đình có cơ hội phát hiện một dòng sai trước khi đưa nó vào lịch. [Luồng hai vai trò](../../app/src/main/java/com/example/mediremind/MainActivity.kt#L281)

### Các màn hình cốt lõi

| Giao diện | Mô tả chức năng & luồng thao tác |
|---|---|
| **Chọn vai trò**<br>[CHÈN ẢNH: chon_vai_tro.png] | Bố/Mẹ chọn **Tôi là Bố / Mẹ**. Người chăm sóc chọn **Tôi là Con cái** trên điện thoại mình. Đây là bước khởi tạo vai trò cho thiết bị. |
| **Ghép đôi hai thiết bị**<br>[CHÈN ẢNH: ghep_doi_hai_thiet_bi.png] | Ảnh ghép hai màn cho thấy mã trên trang lịch của Bố/Mẹ và hai ô mã, số điện thoại bên Con cái. Sau xác nhận, hai máy hiển thị cùng mã gia đình. |
| **Tủ thuốc của Bố/Mẹ trên máy Con cái**<br>[CHÈN ẢNH: tu_thuoc_nguoi_cham_soc.png] | Thẻ **Tủ thuốc** liệt kê thuốc đang quản lý. Nút **+** mở hai lựa chọn chụp đơn bằng AI hoặc nhập thủ công. Biểu tượng xóa trên mỗi thẻ mở bước xác nhận. |
| **Chụp hoặc chọn ảnh đơn**<br>[CHÈN ẢNH: quet_don_thuoc.png] | Người chăm sóc chụp toàn bộ đơn rõ nét hoặc chọn **Thư viện**. Nút **AI** mở cấu hình Gemini. Ảnh minh họa dùng đơn mô phỏng. |
| **Duyệt từng thuốc**<br>[CHÈN ẢNH: duyet_thuoc_tu_don.png] | Đọc lại tên, liều, hướng dẫn, tần suất, ngày bắt đầu và các mốc giờ. Một trường thiếu giờ là ví dụ để thấy người dùng cần bổ sung gì. Form có thể báo còn bao nhiêu thuốc tiếp theo. |
| **Đối chiếu hoạt chất**<br>[CHÈN ẢNH: doi_chieu_hoat_chat.png] | Người chăm sóc đối chiếu thông tin của thuốc mới và thuốc trong tủ với đơn hoặc bao bì. Bấm **Kiểm tra và lưu** khi đã kiểm tra đủ hoạt chất. |
| **Kết quả đối chiếu và cảnh báo nghiêm trọng**<br>[CHÈN ẢNH: canh_bao_tuong_tac.png] | Báo cáo nêu thuốc liên quan, hoạt chất, nguy cơ và nguồn hướng dẫn khi có. Người dùng có thể quay lại. Khi có nguy cơ nghiêm trọng, cần hỏi bác sĩ trước khi cân nhắc tiếp tục. |
| **Lịch uống thuốc trên máy Bố/Mẹ**<br>[CHÈN ẢNH: lich_thuoc_bo_me.png] | Trang lịch có thẻ nghe thử âm thanh, mã ghép, các thẻ thuốc theo cữ và nhóm **Thuốc uống khi cần** nếu có. Thẻ thuốc trình bày tên, liều, hướng dẫn và nút xác nhận. |
| **Liều đến hạn hoặc chưa xác nhận**<br>[CHÈN ẢNH: lieu_den_han_va_xac_nhan.png] | Từ thông báo, mở ứng dụng để xem ngày giờ của từng liều còn chờ. Nút **X** đóng cảnh báo. Nút **Tôi đã uống liều này** ghi nhận riêng dòng được chọn. |
| **Lịch & nhật ký trên máy Con cái**<br>[CHÈN ẢNH: lich_va_nhat_ky_con_cai.png] | Chọn hôm nay để xem giờ đã xác nhận. Chọn một ngày tương lai để thấy nhãn **Lịch dự kiến**. Nên dùng cùng một thuốc mô phỏng trong hai ảnh để người đọc thấy sự khác nhau. |

*Bảng 3.1. Giao diện sản phẩm theo thứ tự sử dụng. Các ảnh dành cho báo cáo dùng dữ liệu thử và số liên hệ đã che.*

## 2. Hướng dẫn sử dụng ứng dụng đầy đủ

### 2.1. Chuẩn bị và cài đặt cho gia đình

1. Chuẩn bị điện thoại Android cho Bố/Mẹ và cho người chăm sóc, đơn thuốc gốc còn áp dụng, bao bì thuốc nếu cần đọc hoạt chất, cùng số điện thoại đang sử dụng của hai bên. Kết nối Internet trên hai máy khi ghép lần đầu.
2. Nhận **APK do nhóm bàn giao** đã cấu hình cùng dịch vụ Firestore. Trong bản dựng của đồ án, tệp dùng cho ca hai điện thoại là `app-debug.apk`. Trên từng máy, mở tệp, chọn **Cài đặt**, rồi chọn **Mở**. Nếu Android yêu cầu cho phép cài ứng dụng từ nguồn đang mở tệp, kiểm tra đúng APK của nhóm trước khi cho phép. Tên mục cài đặt hệ thống có thể khác theo hãng điện thoại. [APK thử nghiệm](../../app/build/outputs/apk/debug/app-debug.apk) · [Hướng dẫn cài ứng dụng trên Android](https://support.google.com/android/answer/9457058?hl=en)
3. Với hai điện thoại riêng, có thể cài cùng bản **Nhắc thuốc** rồi chọn vai trò khác nhau. Khi trình diễn trên một điện thoại, nhóm cung cấp hai bản có mã gói riêng là **Nhắc thuốc - Bố mẹ** và **Nhắc thuốc - Con cái**. Trong từng bản vẫn phải chọn vai trò tương ứng. Mã nguồn dự án có sẵn công cụ dựng cặp APK trình diễn. [Cấu hình hai bản demo](../../app/build.gradle.kts#L47) · [Công cụ chuẩn bị APK](../../scripts/prepare-phone-demo.ps1)
4. Trên Android 13 trở lên, ứng dụng có thể hỏi quyền thông báo khi mở lần đầu. Trên máy Bố/Mẹ, chọn **Cho phép** để nhìn thấy thông báo nhắc. Ở các bước sau, quyền **Camera** dùng khi chụp đơn và quyền **Điện thoại** dùng khi bấm gọi trực tiếp. [Xử lý quyền trong MainActivity](../../app/src/main/java/com/example/mediremind/MainActivity.kt#L142)

### 2.2. Người cao tuổi – thao tác trên máy Bố/Mẹ

#### Bước 1. Tạo mã và chuyển mã cho người chăm sóc

Mở **Nhắc thuốc** và bấm **Tôi là Bố / Mẹ**. Sau khi tạo hồ sơ thành công, màn hình **Lịch uống thuốc** có dòng **Mã ghép đôi** bắt đầu bằng `BA-` và bốn chữ số. Đọc đúng mã này cho người chăm sóc. Khi nhìn thấy “Hôm nay chưa có lịch uống thuốc”, Bố/Mẹ vẫn có thể xem mã trên trang. Người chăm sóc sẽ dùng mã để gửi lịch từ máy của mình. [Màn hình Bố/Mẹ](../../app/src/main/java/com/example/mediremind/ui/screens/ElderlyHomeScreen.kt#L145)

#### Bước 2. Kiểm tra thông báo, báo thức và âm lượng

1. Nếu trang lịch hiện **Nhắc thuốc chưa có đủ quyền**, bấm **Bật thông báo** hoặc **Cấp quyền báo thức** theo nút đang hiện. Chọn cho phép trong cài đặt Android rồi quay lại ứng dụng. Trên Android 12 trở lên, ứng dụng kiểm tra riêng khả năng đặt báo thức chính xác. [Thẻ trạng thái quyền](../../app/src/main/java/com/example/mediremind/ui/screens/ConnectionStatus.kt#L44)
2. Trong **Âm thanh nhắc uống thuốc**, bấm lần lượt **Nghe thử nhắc trước 30 phút** và **Nghe thử báo thức đúng giờ**. Nhờ con nghe cùng để kiểm tra có nghe rõ tên thuốc mẫu.
3. Nếu nghe nhỏ, bấm **Chỉnh âm lượng Báo thức**. Nếu máy báo thiếu giọng đọc, bấm **Tải giọng nữ Google tiếng Việt**, hoàn tất trong cài đặt hệ thống rồi quay lại nghe thử. Ứng dụng ưu tiên giọng phù hợp đã tải về máy. [Thẻ nghe thử](../../app/src/main/java/com/example/mediremind/ui/screens/VoiceReminderSettingsCard.kt#L50)

#### Bước 3. Xem thuốc trong ngày

Sau khi Con cái thêm thuốc, mở **Lịch uống thuốc**. Tìm đúng thẻ theo tên thuốc và giờ ghi trên thẻ. Đọc **liều lượng và hướng dẫn** trước khi dùng. Thẻ được gom dưới **Cữ sáng**, **Cữ tối** hoặc **Thuốc uống khi cần** khi có dữ liệu tương ứng. Luôn lấy giờ cụ thể trên thẻ và chỉ định trên đơn làm căn cứ. Khi danh sách chưa cập nhật, kiểm tra kết nối rồi bấm biểu tượng **Làm mới lịch thuốc** hoặc kéo trang xuống để làm mới. [Các nhóm trên lịch Bố/Mẹ](../../app/src/main/java/com/example/mediremind/ui/screens/ElderlyHomeScreen.kt#L175)

#### Bước 4. Nhận lời nhắc và xác nhận đúng liều

- **Khi nghe nhắc trước 30 phút**, ứng dụng báo một liều sắp đến. Xem thuốc và mốc giờ tương ứng. Lời nhắc trước có mục đích chuẩn bị.
- **Khi đến giờ**, mở ứng dụng từ thông báo, đọc tên thuốc, liều, hướng dẫn và ngày giờ. Dùng thuốc theo chỉ định. Sau khi thực sự đã uống, trên thẻ thường bấm **Tôi đã uống thuốc này**. Nếu đang ở danh sách liều còn chờ, bấm **Tôi đã uống liều này** ở đúng dòng. Thẻ đã ghi nhận hiển thị **Đã uống lúc…**.
- **Nếu chưa uống hoặc không nhớ đã uống chưa**, có thể bấm **X** để đóng cảnh báo và kiểm tra cùng người chăm sóc. Đóng cảnh báo không ghi “Đã uống”. Nếu còn một lượt của ngày trước và một lượt hôm nay, hãy kiểm tra cả ngày lẫn giờ trước khi chạm nút.
- **Với thuốc uống khi cần**, ứng dụng hiển thị một mục riêng và không đặt giờ nhắc cố định. Chỉ ghi nhận khi thực sự đã dùng theo chỉ định. Nhật ký của một mục này chỉ giữ một xác nhận theo lịch/ngày, nên không dùng thẻ để đếm nhiều lần dùng trong cùng ngày.

Căn cứ cho hai cách xác nhận và ràng buộc nhật ký nằm ở [thẻ thuốc](../../app/src/main/java/com/example/mediremind/ui/screens/ElderlyHomeScreen.kt#L379), [cảnh báo liều còn chờ](../../app/src/main/java/com/example/mediremind/ui/screens/MissedDoseOverlay.kt#L64) và [khóa duy nhất theo lịch/ngày](../../app/src/main/java/com/example/mediremind/data/local/DoseLogEntity.kt#L25).

#### Bước 5. Khi mất mạng hoặc cần người thân hỗ trợ

Lịch từng được tải về vẫn có thể xem trên máy. Nếu ứng dụng báo **Đã lưu trên máy. Đang chờ gửi xác nhận sang máy Con cái**, giữ nguyên lần xác nhận. Khi có mạng, mở lại trang lịch. Nếu có thông báo lỗi kèm **Thử lại**, bấm nút đó rồi nhờ con kiểm tra đúng ngày. Nếu đã cấu hình số điện thoại, bấm biểu tượng **Gọi cho con** trên thanh đầu trang và cho phép quyền Điện thoại khi được hỏi. Nút này gọi tới số liên hệ gia đình đã lưu. [Gửi lại nhật ký còn chờ](../../app/src/main/java/com/example/mediremind/ui/viewmodel/HomeViewModel.kt#L107) · [Thao tác gọi trực tiếp](../../app/src/main/java/com/example/mediremind/MainActivity.kt#L169)

### 2.3. Con cái/Người chăm sóc – thao tác trên máy của mình

#### Bước 1. Ghép máy của mình với máy Bố/Mẹ

1. Bảo đảm Bố/Mẹ đã tạo mã. Mở ứng dụng trên máy mình, chọn **Tôi là Con cái**.
2. Nhập **mã ghép đôi của Bố/Mẹ** và **số điện thoại của bạn**. Đây là số để Bố/Mẹ gọi cho bạn. Số hợp lệ có 8–15 chữ số và có thể bắt đầu bằng dấu `+`.
3. Bấm **Xác nhận**. Khi vào màn hình theo dõi, đối chiếu mã đang hiển thị với mã trên máy Bố/Mẹ. Nếu báo mã không tồn tại, đọc lại mã trên máy Bố/Mẹ, kiểm tra Internet rồi nhập lại.
4. Mở biểu tượng **Cài đặt máy Con cái**, điền **Số điện thoại Bố/Mẹ** và bấm **Lưu SĐT Bố/Mẹ** để dùng nút gọi nhanh từ máy mình. Trường **Số điện thoại của bạn (Con cái)** có nút lưu riêng. [Ghép đôi](../../app/src/main/java/com/example/mediremind/ui/viewmodel/RoleSelectionViewModel.kt#L48) · [Cài đặt hai số liên hệ](../../app/src/main/java/com/example/mediremind/ui/screens/CaregiverSettingsScreen.kt#L162)

#### Bước 2A. Thêm một thuốc bằng cách nhập tay

1. Mở **Tủ thuốc**, bấm **+**, chọn **Nhập thuốc thủ công**. Đặt đơn gốc cạnh điện thoại.
2. Điền đúng **Tên thuốc** kèm hàm lượng nếu có trên đơn, **Liều lượng** cho mỗi lần dùng và **Hướng dẫn**. Giữ đầy đủ lưu ý về buổi dùng, cách dùng hoặc thời gian điều trị đã được chỉ định.
3. Chọn **Hằng ngày**, **1 tuần / lần**, **1 tháng / lần**, **1 năm / lần** hoặc **Uống khi cần** theo đơn. Nhập ngày bắt đầu hoặc dùng biểu tượng lịch. Với lịch cố định, dùng **Thêm mốc giờ** để chọn từng giờ. Kiểm tra cả ngày và giờ gợi sẵn của biểu mẫu trước khi lưu.
4. Nếu đơn có cách dùng mà form chưa biểu diễn được, chẳng hạn lịch cách ngày hoặc ngày dừng cụ thể, hỏi bác sĩ/dược sĩ để làm rõ cách theo dõi. Phần hướng dẫn bằng chữ có thể giữ nội dung gốc. Việc ghi số ngày trong hướng dẫn không tự lập ngày dừng báo thức.
5. Bấm **Kiểm tra & lưu thuốc** để chuyển sang đối chiếu hoạt chất ở Bước 3. [Form nhập và kiểm tra lịch](../../app/src/main/java/com/example/mediremind/ui/screens/AddEditMedicineScreen.kt#L166) · [Kiểu lịch được hỗ trợ](../../app/src/main/java/com/example/mediremind/data/repository/Recurrence.kt#L7)

#### Bước 2B. Thêm thuốc bằng cách quét đơn

1. Trong **Tủ thuốc**, bấm **+** rồi chọn **Chụp đơn thuốc bằng AI**. Chọn **Cho phép** nếu muốn chụp bằng camera. Có thể chọn nút **Thư viện** để dùng ảnh có sẵn.
2. Ảnh được gửi đến dịch vụ Gemini của Google để trích xuất dữ liệu. Hãy trao đổi với Bố/Mẹ trước khi gửi ảnh đơn. Nếu gia đình không muốn gửi ảnh hoặc thiếu cấu hình Gemini, dùng **Nhập thuốc thủ công**. Nếu hộp **Kết nối Gemini AI** xuất hiện và gia đình chọn dùng tính năng này, nhập khóa của mình trong ô được che rồi bấm **Lưu và tiếp tục**. Giữ khóa ngoài ảnh minh họa. [Màn cấu hình Gemini](../../app/src/main/java/com/example/mediremind/ui/screens/CameraCaptureScreen.kt#L348)
3. Chụp rõ toàn bộ đơn, tránh cắt tên thuốc hay hướng dẫn ở mép trang. Chờ kết quả rồi đối chiếu **từng dòng** với đơn gốc. Kiểm tra tên và hàm lượng, liều mỗi lần, số lần, hướng dẫn, ngày bắt đầu và giờ. Nếu đơn chỉ ghi “sáng, tối”, ô giờ có thể còn trống. Trao đổi để xác định giờ theo chỉ định trước khi điền.
4. Bấm **Kiểm tra & lưu thuốc** cho thuốc đang xem rồi thực hiện Bước 3. Khi còn thuốc, ứng dụng đưa sang biểu mẫu tiếp theo. Sau thuốc cuối, mở tủ và đếm lại các thuốc so với đơn.
5. Nếu ảnh mờ, Gemini phản hồi quá lâu hoặc không đọc được thuốc, dùng **Thử quét lại ảnh**, chụp ảnh rõ hơn hoặc **Quay lại để nhập thuốc thủ công**. Một kết quả đọc được vẫn cần người chăm sóc kiểm tra. [Xử lý lỗi quét](../../app/src/main/java/com/example/mediremind/ui/screens/CameraCaptureScreen.kt#L390) · [Chuyển sang thuốc tiếp theo](../../app/src/main/java/com/example/mediremind/MainActivity.kt#L367)

#### Bước 3. Đối chiếu hoạt chất và xử lý cảnh báo

Hoạt chất là thành phần có tác dụng của thuốc. Hai hộp mang tên thương mại khác nhau vẫn có thể có hoạt chất trùng. Ở màn **Đối chiếu hoạt chất**, đọc mục thành phần trên bao bì hoặc thông tin trên đơn. Nhập đủ hoạt chất của thuốc phối hợp. Khi cần, dùng **Gợi ý hoạt chất bằng AI**, sau đó kiểm lại từng tên. Bấm **Kiểm tra và lưu** khi danh sách phản ánh đúng thuốc cần theo dõi. [Màn đối chiếu](../../app/src/main/java/com/example/mediremind/ui/screens/MedicineSafetyDialog.kt#L93)

| Kết quả trên màn hình | Người chăm sóc cần làm gì |
|---|---|
| Thuốc được lưu sau bước kiểm tra | Mở **Tủ thuốc** và đối chiếu tên, liều, giờ. Việc phần mềm chưa tìm thấy cảnh báo chỉ có ý nghĩa trong phạm vi dữ liệu đã đối chiếu. |
| Có hoạt chất ngoài phạm vi dữ liệu hoặc thông tin chưa rõ | Đọc tên hoạt chất thiếu dữ liệu, đối chiếu bao bì, nhờ dược sĩ kiểm tra nếu còn nghi ngờ. Có thể chọn **Sửa hoạt chất và kiểm tra lại**. |
| Trùng hoạt chất | Xem hai thuốc liên quan và các hoạt chất bị trùng. Trao đổi với bác sĩ/dược sĩ để xác minh ý định dùng thuốc và tổng liều. Chỉ thực hiện xác nhận đã đọc sau khi hiểu cảnh báo. |
| **Cảnh báo tương tác nghiêm trọng** | Dừng ở màn cảnh báo, có thể bấm **Quay lại**. Liên hệ bác sĩ và cung cấp tên hai thuốc, hoạt chất, dạng dùng. Ứng dụng chỉ cho tiếp tục sau khi đã xem đến cuối, đủ thời gian đọc tối thiểu 6 giây và tự tích **Tôi đã tham khảo ý kiến bác sĩ**. Chỉ tích khi điều đó thực sự đã xảy ra. |
| **Tủ thuốc đã thay đổi** hoặc **Đang chờ máy chủ xác nhận lưu** | Với tủ đã đổi, đọc lại danh sách mới và đối chiếu lại. Khi đang chờ kết quả ghi, giữ bản nhập và chờ phản hồi. Khi có lỗi kết nối, khôi phục mạng và thử lại theo thông báo, tránh tạo thêm một bản nhập giống hệt. |

Điều kiện xác nhận và xử lý thay đổi tủ được triển khai ở [SafetyReport](../../app/src/main/java/com/example/mediremind/data/safety/DrugSafetyModels.kt#L141) và [CaregiverDashboardViewModel](../../app/src/main/java/com/example/mediremind/ui/viewmodel/CaregiverDashboardViewModel.kt#L316).

#### Bước 4. Kiểm tra lịch vừa tạo và theo dõi việc uống thuốc

1. Sau khi thấy thông báo đã lưu, vào **Tủ thuốc** và đọc lại tên, liều, hoạt chất, tần suất và các mốc giờ hiện trên thẻ. Để kiểm tra ngày bắt đầu, mở **Lịch & nhật ký** và chọn ngày tương ứng. Nhờ Bố/Mẹ mở **Lịch uống thuốc** để kiểm tra các liều đến lịch hôm nay.
2. Mở **Lịch & nhật ký**, dùng **Chọn ngày xem lịch thuốc**, mũi tên chuyển ngày hoặc **Về Hôm nay**. **Chưa ghi nhận uống thuốc** nghĩa là chưa có xác nhận khớp. Có thể gọi để hỏi thay vì suy đoán Bố/Mẹ đã bỏ liều.
3. Khi Bố/Mẹ xác nhận, xem dòng **Đã uống lúc…**. Với ngày quá khứ, màn hình trình bày nhật ký đã ghi. Nếu ngày đó trống, thông tin hiện có chưa đủ để kết luận Bố/Mẹ có uống hay không.
4. Chọn ngày tương lai để xem **Lịch dự kiến** hoặc **Tạo lịch từ ngày đang chọn**. Nhãn dự kiến được tính từ tủ thuốc hiện tại. Muốn gọi trực tiếp cho Bố/Mẹ, bấm **Gọi nhanh cho Bố/Mẹ** và cho phép quyền Điện thoại khi được hỏi. [Lịch dự kiến và nhật ký thực tế](../../app/src/main/java/com/example/mediremind/ui/screens/CaregiverDashboardScreen.kt#L148) · [Ghép lần xác nhận với lịch](../../app/src/main/java/com/example/mediremind/data/repository/MedicationCalendar.kt#L36)

#### Bước 5. Quản lý tủ, liên hệ và đổi vai trò

- **Khi cần xóa thuốc theo thay đổi đã được xác minh**, mở **Tủ thuốc**, tìm đúng tên và hàm lượng, bấm biểu tượng xóa rồi đọc tên trong hộp **Xác nhận xóa thuốc?**. Chọn **Hủy** nếu còn nghi ngờ. Lệnh xóa tác động tới dữ liệu tủ và lịch đồng bộ của Bố/Mẹ. Chỉ thao tác sau khi đã đối chiếu đơn mới. [Xác nhận xóa thuốc](../../app/src/main/java/com/example/mediremind/ui/screens/CaregiverDashboardScreen.kt#L242)
- **Khi thay số điện thoại**, vào **Cài đặt máy Con cái**, sửa đúng trường số rồi bấm nút lưu tương ứng. Đợi thông báo lưu thành công.
- **Khi muốn đổi vai trò hoặc ghép máy Con cái với mã khác**, vào **Cài đặt máy Con cái → Hủy ghép đôi / Đổi vai trò**. Đọc hộp xác nhận. Chọn **Đổi vai trò ngay** sẽ xóa vai trò và mã lưu cục bộ trên máy này rồi trở về chọn vai trò. Đây là thao tác đặt lại thiết bị Con cái. Hồ sơ gia đình và thuốc trên Firestore có vòng đời riêng. [Cài đặt và đặt lại vai trò](../../app/src/main/java/com/example/mediremind/ui/screens/CaregiverSettingsScreen.kt#L292) · [Xử lý đặt lại trên thiết bị](../../app/src/main/java/com/example/mediremind/MainActivity.kt#L336)

### 2.4. Xử lý nhanh các tình huống thường gặp

| Hiện tượng | Cách kiểm tra và xử lý |
|---|---|
| Bố/Mẹ chưa thấy thuốc vừa thêm | Đối chiếu mã hai máy, kiểm tra thuốc đã xuất hiện trong tủ, ngày bắt đầu và kiểu lặp. Khôi phục mạng, bấm làm mới trên máy Bố/Mẹ. |
| Đến giờ nhưng không nghe rõ lời nhắc | Kiểm tra thẻ quyền, âm lượng **Báo thức**, gói giọng Việt rồi nghe thử từng loại âm thanh. Xem thuốc có phải loại “khi cần”, liều đã xác nhận hoặc lịch còn ở tương lai không. Đối chiếu lịch gốc trong khi xử lý sự cố. |
| Vừa khởi động lại điện thoại | Mở trang lịch, kiểm tra quyền và mốc tiếp theo. Ứng dụng có cơ chế đặt lại lịch sau khởi động. Với liều đã qua lúc máy tắt, kiểm tra phần liều chưa xác nhận cùng người chăm sóc trước khi xử lý. |
| Quét AI không hoạt động | Kiểm tra mạng, quyền camera nếu chụp, khóa Gemini và chất lượng ảnh. Nếu mở được thư viện, thử chọn ảnh khác. Có thể hoàn thành tác vụ bằng nhập tay. |
| Bấm “Đã uống” nhầm hoặc không nhớ đã uống chưa | Báo ngay cho người chăm sóc để xác minh sự việc. Nhờ bác sĩ/dược sĩ hướng dẫn nếu việc dùng liều tiếp theo chưa rõ. Tuyệt đối tránh uống thêm chỉ để khớp nhật ký. |

## 3. Khuyến cáo an toàn y tế & Miễn trừ trách nhiệm

> **MediRemind chỉ là công cụ hỗ trợ nhắc lịch và theo dõi thông tin dùng thuốc. Ứng dụng không thay thế việc thăm khám, chẩn đoán, kê đơn hay chỉ định của bác sĩ và không thay thế tư vấn của dược sĩ. Luôn đối chiếu đơn thuốc gốc và tuân thủ hướng dẫn của người có chuyên môn.**

**Trách nhiệm đồng hành của gia đình.** Trong quy trình dành cho người cao tuổi, **Con cái/Người chăm sóc phải đồng hành kiểm tra đơn và từng kết quả quét AI trước khi lưu hoặc thay đổi lịch**. Hai bên cùng đọc tên, hàm lượng, liều mỗi lần, cách dùng, thời điểm và thời gian điều trị. Khi thông tin giữa đơn, bao bì và màn hình khác nhau, dừng bước nhập và hỏi lại bác sĩ/dược sĩ. Với người cao tuổi khó đọc hoặc khó nghe, người chăm sóc cần cùng nghe thử và kiểm tra thẻ đầu tiên trên chính điện thoại Bố/Mẹ.

**Giới hạn của AI và dữ liệu tương tác.** Ảnh mờ, chữ viết tay, phần bị che hoặc biến thể tên thương mại có thể dẫn đến sót thuốc, nhầm hàm lượng hay giờ dùng. Một biểu mẫu đã điền đủ vẫn có thể sai. Bộ quy tắc cục bộ chỉ bao phủ một số cặp hoạt chất. Màn hình cho lưu, thiếu cảnh báo hoặc hộp đã tích xác nhận đều không chứng minh một phối hợp thuốc phù hợp với người cụ thể. Khi hỏi bác sĩ/dược sĩ, chuẩn bị danh sách thuốc kê đơn, thuốc không kê đơn và sản phẩm bổ sung đang dùng. [FDA, *Stop – Learn – Go*](https://www.fda.gov/drugs/information-consumers-and-patients-drugs/stop-learn-go-tips-talking-your-pharmacist-learn-how-use-medicines-safely)

**Quên liều, nhầm liều hoặc có cảnh báo.** Không tự bắt đầu, dừng, đổi liều, đổi giờ hoặc uống gấp đôi để bù chỉ dựa vào màn hình. Cách xử lý liều quên phụ thuộc thuốc, thời gian và chỉ định cụ thể. Xem hướng dẫn riêng của thuốc rồi hỏi bác sĩ/dược sĩ khi còn nghi ngờ. Khi nghi dùng quá liều, cần liên hệ y tế ngay và mang theo bao bì thuốc. Nếu có biểu hiện nghiêm trọng, gọi cấp cứu địa phương. [NHS Specialist Pharmacy Service, hướng dẫn về liều bị quên](https://sps.nhs.uk/articles/advising-on-missed-or-delayed-doses-of-medicines/) · [NHS, nhận trợ giúp khi nghi ngộ độc](https://www.nhs.uk/conditions/poisoning/)

**Ý nghĩa của báo thức và nhật ký.** Báo thức phụ thuộc quyền, thiết bị bật, âm lượng và cấu hình giọng nói. Nhật ký thể hiện việc người dùng đã bấm xác nhận. Mất kết nối có thể làm máy Con cái nhận bản ghi muộn. Khi màn hình trống hoặc dữ liệu đến chậm, hãy gọi xác minh với Bố/Mẹ. Quyết định dùng thuốc phải căn cứ vào đơn đang áp dụng và hướng dẫn của bác sĩ/dược sĩ.

## 4. Tài liệu tham khảo

Các nguồn trực tuyến được đối chiếu ngày **18/12/2026**. Tài liệu học phần xác định bố cục và cách trình bày. Phiên bản thư viện, tên lớp, cấu trúc dữ liệu và hành vi đã triển khai được dẫn về chính mã nguồn MediRemind.

| STT | Tài liệu tham khảo | Nguồn |
|---:|---|---|
| 1 | Giảng viên học phần Mobile App. (11/2025, theo tên tệp). *Khung báo cáo bài tập nhóm*. | Tài liệu học phần do nhóm cung cấp, `Yeu cau bai tap nhom Mobile App 11.2025.docx`. |
| 2 | Bùi Tuấn Dũng. (2025). *Báo cáo BTL cá nhân – Ứng dụng theo dõi lịch sử gia đình*. Học viện Công nghệ Bưu chính Viễn thông. | Bản DOCX tham khảo khóa trước do nhóm cung cấp. Dùng mẫu bảng ảnh và cách trình bày danh mục nguồn. |
| 3 | Nhóm MediRemind. (2026). *MediRemind, phiên bản 1.0*. Mã nguồn và cấu hình Android. | [Cấu hình module app](../../app/build.gradle.kts) · [Mã nguồn ứng dụng](../../app/src/main/java/com/example/mediremind) |
| 4 | Nhóm MediRemind. (16/12/2026). *Báo cáo kiểm thử tủ thuốc Android*. Kèm kết quả unit test của bản debug tại workspace. | [Hồ sơ kiểm thử tủ thuốc](../../reports/kiem-thu-tu-thuoc-2026-12-16.md) · [Kết quả Gradle](../../app/build/reports/tests/testDebugUnitTest/index.html) |
| 5 | Medisafe. (29/10/2026). *What is a Medfriend and how does the feature work?* Medisafe Help Center. | [Tài liệu Medfriend](https://help-center.medisafe.com/en/articles/8097801-what-is-a-medfriend-and-how-does-the-feature-work) |
| 6 | smartpatient GmbH. (Không ghi năm). *MyTherapy – Medication Reminder and Pill Tracker App*. | [Trang sản phẩm](https://www.mytherapyapp.com/) · [Bản Android trên Google Play](https://play.google.com/store/apps/details?id=eu.smartpatient.mytherapy&hl=en&gl=US) |
| 7 | Google, Android Developers. *Compose UI Architecture*. | [Kiến trúc giao diện Compose](https://developer.android.com/develop/ui/compose/architecture) |
| 8 | Google, Android Developers. *Save data in a local database using Room*. | [Tài liệu Room](https://developer.android.com/training/data-storage/room) |
| 9 | Google, Android Developers. *Schedule alarms* và *AlarmManager*. | [Hướng dẫn báo thức](https://developer.android.com/develop/background-work/services/alarms) · [API AlarmManager](https://developer.android.com/reference/android/app/AlarmManager) |
| 10 | Google, Android Developers. *Capture an image*. CameraX. | [Tài liệu chụp ảnh](https://developer.android.com/media/camera/camerax/take-photo) |
| 11 | Google Firebase. *Get realtime updates with Cloud Firestore*. | [Listener và snapshot](https://firebase.google.com/docs/firestore/query-data/listen) |
| 12 | Google Firebase. *Transactions and batched writes*. | [Giao dịch Firestore](https://firebase.google.com/docs/firestore/manage-data/transactions) |
| 13 | Google. *Structured outputs*. Gemini API. | [Tài liệu đầu ra có cấu trúc](https://ai.google.dev/gemini-api/docs/structured-output) |
| 14 | U.S. Food and Drug Administration. *5 Medication Safety Tips for Older Adults*. | [Hướng dẫn an toàn dùng thuốc cho người cao tuổi](https://www.fda.gov/consumers/consumer-updates/5-medication-safety-tips-older-adults) |
| 15 | U.S. Food and Drug Administration. *Stop – Learn – Go: Tips for Talking with Your Pharmacist to Learn How to Use Medicines Safely*. | [Nội dung trao đổi với dược sĩ](https://www.fda.gov/drugs/information-consumers-and-patients-drugs/stop-learn-go-tips-talking-your-pharmacist-learn-how-use-medicines-safely) |
| 16 | NHS Specialist Pharmacy Service. *Advising on missed or delayed doses of medicines*. | [Hướng dẫn về liều bị quên hoặc chậm](https://sps.nhs.uk/articles/advising-on-missed-or-delayed-doses-of-medicines/) |
| 17 | Medicines and Healthcare products Regulatory Agency. *Topical miconazole, including oral gel: reminder of potential for serious interactions with warfarin*. Nguồn của một quy tắc trong bộ dữ liệu. | [Thông tin an toàn thuốc của MHRA](https://www.gov.uk/drug-safety-update/topical-miconazole-including-oral-gel-reminder-of-potential-for-serious-interactions-with-warfarin) |
| 18 | Google. *Android 8.0 Features and APIs* và hướng dẫn cài ứng dụng trên Android. | [Phiên bản Android và API](https://developer.android.com/about/versions/oreo/android-8.0) · [Hướng dẫn cài đặt](https://support.google.com/android/answer/9457058?hl=en) |
| 19 | National Health Service. *Poisoning*. Thông tin nhận trợ giúp y tế khi nghi ngộ độc. | [Hướng dẫn của NHS](https://www.nhs.uk/conditions/poisoning/) |
