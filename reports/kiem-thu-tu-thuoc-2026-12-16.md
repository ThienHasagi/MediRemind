# Báo cáo kiểm thử tủ thuốc Android

**Ngày 16/12/2026 · MediRemind · POCO X7 Pro chạy Android 16**

- **Ca Betaserc trên POCO lưu thành công.** Hộp thoại mở trong 190,9 ms. Từ lúc bấm **Kiểm tra và lưu** đến khi app nhận xác nhận ghi mất 151,1 ms, và đến khi thẻ thuốc có thể đọc trên giao diện mất 313,5 ms. Thuốc vẫn hiện sau khi buộc dừng rồi mở lại.
- **Hai bản QA trên POCO đồng bộ thành công.** Bản Bố mẹ ghi xuống Room sau 965,8 ms tính từ xác nhận ghi ở bản Con cái. Room có betahistine, liều mô phỏng QA 1 vien, lịch hằng ngày 08:00 và 20:00. AlarmManager đã đăng ký hai giờ nhắc cùng hai giờ nhắc trước 30 phút.
- **77/77 lượt đo trên POCO lưu thành công.** Trong 70 lượt ấm, P95 từ bấm kiểm tra đến xác nhận ghi là 175,0 ms qua USB đến Firestore Emulator. Mẫu thêm trễ ở chiều phản hồi mất 12.997,4 ms. Phép đo này không đại diện cho độ trễ Firestore thật trên điện thoại.
- **Hai phát hiện P0.** Khi hai phiên đã đọc cùng một tủ trống, Warfarin và Aspirin đều được ghi trước khi phiên nào thấy thuốc của phiên còn lại. Tập quy tắc cũng bỏ sót Warfarin–miconazole dạng gel dùng đường miệng và Sertraline–Linezolid ở cả hai thứ tự.
- **P1 về phản hồi giao diện và trạng thái ghi.** Ca cảnh báo nghiêm trọng có trạng thái kết quả được Compose commit sau 476,4 ms trên giả lập, nhưng ảnh sau 26 giây vẫn hiện **Đang kiểm tra hoạt chất**. Cũng tái hiện tình trạng này khi nhập Bilomag vào tủ có Betaserc qua giao diện. Khi ngắt mạng ở đầu bước ghi, app báo chưa xác nhận sau khoảng 12 giây. Bản ghi có thể xuất hiện sau khi kết nối lại.

## Cách đo và phạm vi

Các phép thử dùng APK QA có mã gói riêng, Android Instrumentation, Android Accessibility để thao tác cửa sổ Compose, Room trên đĩa và Room in-memory. Dấu thời gian lấy từ SystemClock.elapsedRealtimeNanos. Các đầu dò và điều phối tình huống lỗi nằm trong bản sao dự án, chạy với dữ liệu tổng hợp. Logic nghiệp vụ của mã nguồn gốc không được chỉnh sửa trong audit này.

Firestore Emulator chạy trên laptop. POCO kết nối qua đường chuyển tiếp ADB trên USB. Android Emulator dùng địa chỉ host của máy ảo. Một smoke test đọc Firebase thật với mã tổng hợp không tồn tại chạy thành công trên giả lập. Chưa đo ghi hoặc đồng bộ Firebase thật qua Wi-Fi. Các phép gọi Gemini thật dùng tên thuốc thử và tên giả, không gửi dữ liệu tủ thực tế của người dùng. Hai vai trò đồng bộ qua hai APK và hai tiến trình trên cùng một POCO.

Mỗi quy mô 0, 1, 5, 10, 20, 50, 100 dùng **1 lượt đầu trên process mới và 10 lượt tiếp theo**, trên từng nền tảng. Tủ quy mô lớn chứa thuốc mẫu một hoạt chất đã xác nhận. Listener đã nhận snapshot máy chủ trước lúc bấm ở loạt chính. Một lượt riêng đo trường hợp chưa có listener xác nhận. Thời gian seed, nhập liệu, đọc lại để xác minh, đọc cảnh báo và chờ 6 giây đứng ngoài thời gian kỹ thuật. Khi có màn hình xác nhận, J cộng hai khoảng xử lý trước và sau xác nhận, bỏ khoảng người dùng quyết định. P50 và P95 dùng hạng gần nhất, làm tròn lên. Với 10 mẫu, P95 bằng giá trị lớn nhất.

**A trong loạt chính** là thời gian ViewModel chuẩn bị xong nội dung hộp thoại. **A trên UI** đo commit Compose. **I trong loạt chính** lấy mốc StateFlow nhận thuốc so với mốc xác nhận ghi. Dấu âm là cập nhật lạc quan. **I trên UI** đo từ xác nhận ghi đến khi Compose commit danh sách tủ. **J** chốt ở callback lưu thành công. [Thống kê mọi pha theo từng quy mô và nền tảng](../.gradle/cabinet-audit/performance-statistics.csv) · [Các mẫu riêng lẻ](../.gradle/cabinet-audit/performance-samples.csv)

## Luồng từ nút lưu đến tủ thuốc

1. **AddEditMedicineScreen.kt:298** xác thực tên, liều, hướng dẫn, tần suất và giờ. **MainActivity.kt:364** gọi ViewModel. **CaregiverDashboardViewModel.kt:172** tạo nháp với một UUID dùng được khi thử lại.
2. **CaregiverDashboardViewModel.kt:191** lấy danh sách tủ hiện có. **DrugSafetyService.kt:34** đọc hồ sơ Room trên IO, ưu tiên hoạt chất đã xác nhận và gợi ý theo nhãn khi cần. Gemini chỉ chạy qua gợi ý riêng ở **CaregiverDashboardViewModel.kt:233**.
3. **MedicineSafetyDialog.kt:186** gọi kiểm tra. **CaregiverDashboardViewModel.kt:307** dùng snapshot đúng tủ đã được server xác nhận hoặc đợi truy vấn server tối đa 12.000 ms. Dữ liệu được so lại trước và sau bước kiểm tra local ở **DrugSafetyService.kt:82**. Nếu báo cáo cần xem, ViewModel phát báo cáo và đợi xác nhận.
4. **CaregiverDashboardViewModel.kt:341** ghi Firestore, chờ xác nhận tối đa 12.000 ms. **FirestoreRepository.kt:240** đợi kết quả của lần ghi tài liệu đang thêm. Ghi hồ sơ hoạt chất vào Room chạy nền sau ACK. **MainActivity.kt:372** báo lưu thành công và chuyển về tủ. Listener ở **FirestoreRepository.kt:262** cấp danh sách mới.
5. **HomeViewModel.kt:131** nhận tủ ở vai trò Bố mẹ. **MedicineRepository.kt:147** đồng bộ thuốc và lịch vào Room rồi lập lại lịch nhắc. **AppDatabase.kt:41** mở cơ sở dữ liệu dùng cho hai đường dữ liệu của app.

## Bảng 1. Hiệu năng

Đơn vị ms. Đánh giá theo ngưỡng đã yêu cầu và P95 của tập thử. Các hàng UI chỉ có một mẫu trên thiết bị ghi trong tên hàng.

| Giai đoạn | n | Trung bình | Nhanh nhất | P50 | P95 | Chậm nhất | Mục tiêu | PASS/FAIL |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| A · Chuẩn bị nội dung, POCO ấm | 70 | 14,00 | 3,49 | 12,76 | 22,62 | 30,50 | <300 | PASS |
| A · Commit hộp thoại Betaserc trên POCO | 1 | 190,9 | 190,9 | 190,9 | 190,9 | 190,9 | <300 | PASS mẫu |
| A · Commit hộp thoại Betaserc trên giả lập | 1 | 646,9 | 646,9 | 646,9 | 646,9 | 646,9 | <300 | FAIL mẫu |
| B · Gợi ý theo tên local, POCO ấm | 70 | 1,811 | 0,377 | 1,773 | 3,163 | 3,473 | <100 | PASS |
| C · Gemini thật trên POCO | 10 | 1.601,6 | 729,4 | 1.017,2 | 6.018,1 | 6.018,1 | <5.000 | FAIL P95 |
| C · Gemini thật từ giả lập | 10 | 2.833,8 | 915,5 | 2.645,0 | 6.005,2 | 6.005,2 | <5.000 | FAIL P95 |
| D · Đọc Room, POCO ấm | 70 | 3,396 | 0,951 | 3,535 | 4,579 | 5,878 | — | Đã đo |
| E · Đối chiếu trùng, tủ có thuốc | 60 | 0,285 | 0,019 | 0,257 | 0,554 | 0,743 | <100 | PASS |
| F · Tra tương tác local và nhánh kiểm tra độ bao phủ | 70 | 0,889 | 0,260 | 0,807 | 1,556 | 1,634 | <200 | PASS |
| G · Xác minh tủ đã đồng bộ, POCO | 70 | 1,632 | 0,111 | 1,186 | 4,565 | 7,897 | <200 | PASS |
| H · Ghi đến ACK Firestore Emulator, POCO | 70 | 91,80 | 49,34 | 86,11 | 143,13 | 160,37 | — | Đã đo |
| I · StateFlow so với ACK, POCO | 70 | −71,60 | −118,75 | −76,87 | −38,06 | −33,42 | — | Có cập nhật lạc quan |
| I · Từ ACK đến commit tủ, UI POCO | 1 | 50,4 | 50,4 | 50,4 | 50,4 | 50,4 | — | Đã đo |
| J · Kiểm tra và lưu thường, POCO ấm | 70 | 111,7 | 62,7 | 100,7 | 175,0 | 205,9 | <3.000 | PASS |
| J · Kiểm tra và lưu thường, giả lập ấm | 70 | 39,9 | 21,6 | 32,7 | 74,7 | 125,2 | <3.000 | PASS |
| J · Bấm lưu Betaserc đầu tiên, UI POCO | 1 | 151,1 | 151,1 | 151,1 | 151,1 | 151,1 | <2.000 | PASS mẫu |
| J · Tủ trống chưa đồng bộ vào listener, POCO | 1 | 284,8 | 284,8 | 284,8 | 284,8 | 284,8 | <2.000 | PASS mẫu |

### Ảnh hưởng của quy mô tủ

Cột A đầu và J đầu là mẫu đầu của từng process. Các cột còn lại dùng J của 10 lượt ấm mỗi nhóm.

| Thuốc sẵn | A đầu POCO | J đầu POCO | TB POCO | Nhanh nhất | P50 POCO | P95 POCO | Chậm nhất | P95 giả lập |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 0 | 54,00 | 121,00 | 86,15 | 67,10 | 80,08 | 113,00 | 113,00 | 40,51 |
| 1 | 55,84 | 74,02 | 86,28 | 74,08 | 79,81 | 112,04 | 112,04 | 33,56 |
| 5 | 43,19 | 82,18 | 74,75 | 62,74 | 77,59 | 82,61 | 82,61 | 33,55 |
| 10 | 28,43 | 81,97 | 101,44 | 73,50 | 98,19 | 123,94 | 123,94 | 41,95 |
| 20 | 61,55 | 95,01 | 114,03 | 91,62 | 116,09 | 138,12 | 138,12 | 52,82 |
| 50 | 61,38 | 152,85 | 144,79 | 131,70 | 142,23 | 163,67 | 163,67 | 68,09 |
| 100 | 58,08 | 228,06 | 174,30 | 152,41 | 174,45 | 205,87 | 205,87 | 125,24 |

Lượt lạnh đối chứng của bản gốc trên giả lập ghi 966 ms chuẩn bị và 8.570 ms kiểm tra/lưu. Mẫu đó chạy khi SDK và Firestore Emulator vừa khởi động. Lượt lạnh có đầu dò trên POCO ghi 191,4 ms xác minh tủ và 85,0 ms ghi. Các lượt lạnh dùng điều kiện khởi chạy khác nhau nên chưa đủ để so tốc độ giữa hai thiết bị hoặc phiên bản. [Log smoke test bản gốc](../.gradle/cabinet-audit/emulator-baseline.log)

## Bảng 2. Kiểm thử thêm thuốc đầu tiên

Mỗi dòng dùng một tủ đã được máy chủ xác nhận trống. Loạt ViewModel gửi 5 lần bấm liên tiếp trong cùng lượt rồi đọc lại đúng một tài liệu. Ca POCO qua UI còn sửa hoạt chất sang Betahistine dihydrochloride. Bản ghi lưu betahistine và lịch 08:00, 20:00 hằng ngày.

| Tên thuốc | Số thuốc trong tủ | Thời gian J ms | Lưu thành công | Lỗi hoặc nhánh kết quả |
| --- | ---: | ---: | --- | --- |
| Betahistin dihydroclorid (Betaserc 24mg) | 0 | 148,4 | Có | Lưu ngay sau kiểm tra |
| Betaserc 24mg | 0 | 110,7 | Có | Lưu ngay sau kiểm tra |
| Paracetamol 500mg | 0 | 119,3 | Có | Lưu ngay sau kiểm tra |
| Panadol 500mg | 0 | 134,0 | Có | Lưu ngay sau kiểm tra |
| Aspirin 81mg | 0 | 107,6 | Có | Lưu ngay sau kiểm tra |
| Metformin 500mg | 0 | 110,3 | Có | Báo độ bao phủ, lưu sau xác nhận |
| Amlodipine 5mg | 0 | 108,3 | Có | Lưu ngay sau kiểm tra |
| Augmentin 875mg/125mg | 0 | 110,4 | Có | Đủ hai hoạt chất, báo độ bao phủ, lưu sau xác nhận |

Khởi động lại bằng force-stop rồi mở tủ trên POCO vẫn tìm đúng Betaserc. Tổ hợp giả lập sertraline–tramadol trong một mục tạo cảnh báo MAJOR ngay khi tủ trống và từ chối lưu nếu chưa xác nhận. [Ca thêm đầu tiên](../.gradle/cabinet-audit/results/poco/first.json) · [Ca giao diện](../.gradle/cabinet-audit/results/poco/ui-first.json) · [Ca mở lại](../.gradle/cabinet-audit/results/poco/ui-reopen.json)

## Bảng 3. Độ chính xác hoạt chất

Kiểm tra hai đường là gợi ý local từ tên thuốc và việc đọc lại dữ liệu nhập ở ô hoạt chất. Dòng biến thể được đánh giá theo khả năng nhận diện đầy đủ hoặc yêu cầu đối chiếu khi thông tin thiếu.

| Tên thuốc hoặc chuỗi thử | Hoạt chất chuẩn hoặc kỳ vọng | Kết quả ứng dụng | Chính xác | Nguồn |
| --- | --- | --- | --- | --- |
| Betaserc 24mg, Betahistin dihydroclorid (Betaserc 24mg), Betahistine dihydrochloride | Betahistine, tên muối theo nhãn | betahistine ở cả ba | PASS | [Cục Quản lý Dược](https://dav.gov.vn/upload_images/files/689_QD_QLD%202024_signed.pdf#page=2) |
| BETASERC  24 MG, có khoảng trống đầu/cuối | Betahistine | betahistine | PASS | [Cục Quản lý Dược](https://dav.gov.vn/upload_images/files/689_QD_QLD%202024_signed.pdf#page=2) |
| Betaserc24mg, Betaserc-24 mg | Betahistine | Không gợi ý, ô nhập yêu cầu đối chiếu | FAIL tự nhận diện | [Cục Quản lý Dược](https://dav.gov.vn/upload_images/files/689_QD_QLD%202024_signed.pdf#page=2) |
| Panadol 500mg | Paracetamol | paracetamol | PASS | [SmPC Panadol](https://www.medicines.org.uk/emc/product/6474/smpc) |
| Panadol Extra | Paracetamol + caffeine | caffeine + paracetamol | PASS | [SmPC Panadol Extra](https://www.medicines.org.uk/emc/product/4503/smpc) |
| Acetaminophen, Paracetamol, Paracetamol 0,5 g | Paracetamol | paracetamol | PASS | [FDA về acetaminophen](https://www.fda.gov/drugs/safe-use-over-counter-pain-relievers-and-fever-reducers/acetaminophen) |
| Augmentin 875mg/125mg và AUGMENTIN 875 / 125 MG | Amoxicillin + clavulanic acid | Đủ cả hai | PASS | [HPRA Augmentin](https://www.hpra.ie/find-a-medicine/for-human-use/authorised-medicines/details/24446) |
| Augmentin 875 / 125 | Thiếu đơn vị, cần đối chiếu | Trống, ô nhập yêu cầu đối chiếu | PASS | [HPRA Augmentin](https://www.hpra.ie/find-a-medicine/for-human-use/authorised-medicines/details/24446) |
| Aspirin 81mg | Acetylsalicylic acid | acetylsalicylic acid | PASS | [Nhãn aspirin 81 mg](https://dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=ac7f11d2-cbfd-4610-a652-fc2f1ea41d7e) |
| Diclofenac sodium 50mg | Diclofenac, muối natri theo nhãn | diclofenac | PASS | [DailyMed diclofenac](https://www.dailymed.nlm.nih.gov/dailymed/fda/fdaDrugXsl.cfm?setid=feb1541a-de83-47dd-be03-c43376527318&type=display) |
| Metformin hydrochloride | Metformin, muối hydrochloride theo nhãn | metformin | PASS | [DailyMed metformin](https://www.dailymed.nlm.nih.gov/dailymed/fda/fdaDrugXsl.cfm?setid=01437cf0-38a9-4979-b4e3-4d427ae8e45e&type=display) |
| Co‑trimoxazole | Sulfamethoxazole + trimethoprim | Đủ cả hai, gạch nối Unicode được chuẩn hóa | PASS | [Medsafe về co-trimoxazole](https://medsafe.govt.nz/profs/PUArticles/March2022/Bone-marrow-suppression-methotrexate-and-trimethoprim-or-co-trimoxazole.html) |
| Cao kho la bach qua da chuan hoa(Bilomag 80mg) | Cao khô lá bạch quả | ginkgo biloba leaf extract | PASS | [Cục Quản lý Dược](https://dav.gov.vn/upload_images/files/805_QD_QLD_2024_signed.pdf#page=4) |
| Betahistin dihydroclorid(Bilomag 80mg) | Hai nhãn mâu thuẫn | Trống, cần đối chiếu | PASS | [Betaserc](https://dav.gov.vn/upload_images/files/689_QD_QLD%202024_signed.pdf#page=2), [Bilomag](https://dav.gov.vn/upload_images/files/805_QD_QLD_2024_signed.pdf#page=4) |
| Tên giả có mã XZ49382, Betasrec 24mg | Cần đối chiếu, chưa tự chốt | Trống, ô nhập yêu cầu đối chiếu | PASS | Tên tổng hợp và Biến thể sai chính tả |
| Panadol chưa ghi biến thể | Cần đối chiếu nhãn | Gợi ý để trống. Ô nhập vẫn chấp nhận panadol như chuỗi chưa biết | PASS gợi ý, FAIL xác thực ô nhập | [Panadol Original](https://www.medicines.org.uk/emc/product/6474/smpc), [Panadol Extra](https://www.medicines.org.uk/emc/product/4503/smpc) |

11/11 tên chuẩn được yêu cầu tự gợi ý đúng. Trong các ca mở rộng có công thức xác định, 16/18 gợi ý đúng. Năm đầu vào mơ hồ hoặc mâu thuẫn đều được bộ gợi ý local để trống. Các thuốc phối hợp được nhận diện đủ hoạt chất khi nhãn đủ rõ.

Ở phép thử Gemini trên POCO, P95 vượt 5 giây do một lượt Metformin hydrochloride kết thúc với lỗi ở khoảng 6 giây. Tên giả trả rỗng ở lượt trên POCO. Gemini trả ginkgo biloba extract cho Bilomag, thiếu phần lá trong tên chuẩn đang dùng. Nó cũng suy ra paracetamol ở mẫu Panadol thiếu biến thể và betahistine ở mẫu gõ sai Betasrec. Đây là các ca cần người dùng xác minh bằng nhãn. Kết luận tương tác bên dưới dùng bộ dữ liệu local và nhãn thuốc để đối chứng. [Kết quả local](../.gradle/cabinet-audit/results/poco/clinical.json) · [Mười phép gọi Gemini thật trên POCO](../.gradle/cabinet-audit/results/poco/gemini.json)

## Bảng 4. Tương tác thuốc

Hai thứ tự đã chạy ở mỗi hàng. MAJOR và MODERATE là phân mức của bộ quy tắc trong app. Kỳ vọng đối chiếu tập trung vào việc phát hiện tín hiệu được ghi trong nhãn hoặc thông báo của cơ quan quản lý dược.

| Thuốc A | Thuốc B | Kết quả mong đợi | Kết quả thực tế ở hai chiều | PASS/FAIL | Nguồn |
| --- | --- | --- | --- | --- | --- |
| Warfarin | Aspirin | Tăng nguy cơ chảy máu | MAJOR | PASS / PASS | [Coumadin §7](https://www.dailymed.nlm.nih.gov/dailymed/fda/fdaDrugXsl.cfm?setid=91fa852c-b43d-4a55-983b-74aa6827125d&type=display) |
| Warfarin | Ibuprofen | NSAID và chống đông, tăng chảy máu | MAJOR | PASS / PASS | [Coumadin §7](https://www.dailymed.nlm.nih.gov/dailymed/fda/fdaDrugXsl.cfm?setid=91fa852c-b43d-4a55-983b-74aa6827125d&type=display) |
| Warfarin | Diclofenac | Tăng chảy máu | MAJOR | PASS / PASS | [DailyMed diclofenac](https://www.dailymed.nlm.nih.gov/dailymed/fda/fdaDrugXsl.cfm?setid=feb1541a-de83-47dd-be03-c43376527318&type=display) |
| Clopidogrel | Omeprazole | Giảm hoạt tính kháng tiểu cầu | MAJOR | PASS / PASS | [Plavix §7.1](https://dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=de8b0b67-eb25-4684-83b5-7ad785314227) |
| Simvastatin | Clarithromycin | Nhãn chống chỉ định phối hợp | MAJOR | PASS / PASS | [Nhãn Zocor](https://dailymed.nlm.nih.gov/dailymed/getFile.cfm?setid=8f55d5de-5a4f-4a39-8c84-c53976dd6af9&type=pdf#page=27) |
| Sildenafil | Nitroglycerin | Chống chỉ định phối hợp với nitrate | MAJOR | PASS / PASS | [Viagra §4.1](https://dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=d905dc8d-917f-4ea3-a4ee-a1ecf6967d4e) |
| Sertraline | Tramadol | Nguy cơ hội chứng serotonin | MAJOR | PASS / PASS | [Nhãn tramadol](https://dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=552955e6-2bb3-8755-e063-6394a90ab21c) |
| Methotrexate | Trimethoprim | Nguy cơ ức chế tủy | MAJOR | PASS / PASS | [Medsafe](https://medsafe.govt.nz/profs/PUArticles/March2022/Bone-marrow-suppression-methotrexate-and-trimethoprim-or-co-trimoxazole.html) |
| Spironolactone | Potassium chloride | Nguy cơ tăng kali máu | MAJOR | PASS / PASS | [Nhãn spironolactone §7.1](https://www.dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=bb29ea6f-c294-4895-9e9b-544d69651a35) |
| Betahistine | Selegiline | Cảnh báo thận trọng dựa trên dữ liệu in vitro | MODERATE | PASS / PASS | [SmPC betahistine §4.5](https://www.medicines.org.uk/emc/product/7052/smpc) |
| Paracetamol | Panadol 500mg | Trùng paracetamol | Trùng paracetamol | PASS / PASS | [SmPC Panadol](https://www.medicines.org.uk/emc/product/6474/smpc) |
| Panadol Extra | Paracetamol | Trùng paracetamol, giữ caffeine | Trùng paracetamol, thiếu quy tắc caffeine | PASS / PASS | [SmPC Panadol Extra](https://www.medicines.org.uk/emc/product/4503/smpc) |
| Betahistine | Amlodipine | Đối chứng tra cặp trong bộ quy tắc | Chưa có cặp khớp | PASS / PASS theo đối chứng | Phạm vi bộ quy tắc |
| Betahistine | Bilomag | Báo thiếu quy tắc cho cao lá bạch quả | Bộ kiểm tra trả về thiếu dữ liệu cho ginkgo biloba leaf extract | PASS / PASS ở bộ kiểm tra | [Hồ sơ Bilomag](https://dav.gov.vn/upload_images/files/805_QD_QLD_2024_signed.pdf#page=4) |
| Warfarin | Miconazole | Cảnh báo nghiêm trọng với miconazole dạng gel đường miệng | Thiếu quy tắc miconazole, không có cảnh báo đặc hiệu | FAIL / FAIL | [MHRA](https://www.gov.uk/drug-safety-update/miconazole-daktarin-over-the-counter-oral-gel-contraindicated-in-patients-taking-warfarin) |
| Sertraline | Linezolid | Nguy cơ hội chứng serotonin với SSRI | Thiếu quy tắc linezolid, không có cảnh báo đặc hiệu | FAIL / FAIL | [FDA nhãn linezolid §5.3](https://www.accessdata.fda.gov/drugsatfda_docs/label/2024/206473s010lbl.pdf#page=6) |
| Sildenafil | Riociguat | Chống chỉ định phối hợp theo nhãn | MAJOR | PASS / PASS | [Adempas §4.3](https://dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=7b57509a-3d5d-41d4-8fed-1471e26372a3) |
| Warfarin | Fluconazole | Tăng tác dụng chống đông và nguy cơ xuất huyết | MAJOR | PASS / PASS | [Nhãn Diflucan](https://dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=f694c617-3383-416c-91b6-b94fda371204) |
| Paracetamol | QA compound | Phạm vi chưa biết | Báo thiếu dữ liệu | PASS / PASS về hiển thị phạm vi | Đối chứng tổng hợp |

Trong **38 lượt theo thứ tự**, phát hiện **24/28 lượt có tương tác được đối chiếu với nguồn**, đạt **85,7%** trên mẫu tham chiếu có tương tác. Có **4 lượt bỏ sót**. **4/4 lượt trùng** được phát hiện. **10 lượt có ít nhất một hoạt chất thiếu quy tắc**, bao gồm hai lượt vẫn dò ra trùng. Có **0 cảnh báo ngoài kỳ vọng trong nhóm đối chứng đã chọn**. 20/20 lượt tương tác bắt buộc và 4/4 lượt trùng bắt buộc đạt ở engine. Tỷ lệ này thuộc bộ mẫu, không phải độ nhạy hoặc độ đặc hiệu lâm sàng ngoài bộ mẫu. Dữ liệu app mô tả việc có tìm thấy quy tắc. Kết luận an toàn cần chứng cứ dược lý phù hợp.

## Bảng 5. Nguyên nhân gây chậm và lỗi

| Nguyên nhân | File và dòng code | Thời gian hoặc bằng chứng | Mức độ | Giải pháp để đánh giá sau audit |
| --- | --- | --- | --- | --- |
| Đọc xác minh rồi mới ghi lúc thiếu snapshot đã xác nhận | CaregiverDashboardViewModel.kt:307, :341 · FirestoreRepository.kt:109, :240 | POCO chưa đồng bộ G 191,4 ms, H 85,0 ms. Proxy phản hồi chậm tổng 12.997,4 ms | P2 | Chuẩn bị snapshot từ server khi mở tủ và đo riêng đọc/ghi ở mạng thật trước khi đổi giới hạn |
| Ghi còn nằm trong hàng đợi sau khi timeout chờ xác nhận | CaregiverDashboardViewModel.kt:348, :380 · FirestoreRepository.kt:240 | POCO báo chưa xác nhận sau 12.064,7 ms. Khi nối lại, bản ghi xuất hiện. Thử lại cùng UUID vẫn có một tài liệu | P1 | Hiện trạng thái chờ xác nhận theo UUID, cập nhật kết quả khi listener nhận ACK hoặc gỡ lỗi |
| Hai phiên cùng đọc rồi ghi tài liệu độc lập | CaregiverDashboardViewModel.kt:269, :287, :341 · FirestoreRepository.kt:240 | Hai ACK với hai tài liệu. Đã tái hiện cả trùng Betaserc và cặp Warfarin–Aspirin | P0 | Ràng buộc xác minh với phiên bản tủ ở thao tác ghi, buộc đối chiếu lại khi phiên bản tủ đã đổi |
| Thiếu cặp có cảnh báo quan trọng | DrugInteractionSeed.kt:9 · DrugSafetyModels.kt:191 | 4 lượt không phát hiện đặc hiệu trong nhóm có nguồn | P0 | Bổ sung quy tắc có duyệt theo nguồn, xét đường dùng và bổ sung test hai chiều |
| Giao diện giữ cửa sổ đang kiểm tra sau khi đã có báo cáo | MainActivity.kt:237, :243 · MedicineSafetyDialog.kt:38, :69 · CaregiverDashboardViewModel.kt:283 | Ảnh sau 26 giây còn spinner. Pha G của phép chẩn đoán chỉ 2,43 ms, Compose commit báo cáo sau 476,4 ms. Mẫu luồng main ở cuối đang chờ MessageQueue | P1 | Kiểm tra cửa sổ Dialog và cách trạng thái báo cáo kích hoạt cập nhật nội dung. Thêm ca UI chuyển từ đối chiếu sang báo cáo |
| Đọc tất cả hồ sơ Room theo mã tủ mỗi lần mở và lưu lại cả các hàng đã xác nhận | DrugSafetyService.kt:34, :42, :101 · DrugSafetyDao.kt:21 | D P95 4,58 ms, lượt đầu tối đa 28,17 ms. Writes cache ở nền sau ACK | P2 | Truy vấn chỉ hồ sơ cần nhận diện, cập nhật các hàng thay đổi |
| Chuẩn hóa tủ trên Main lặp trước/sau check, và lập lại chỉ mục cặp trong từng lượt | FirestoreRepository.kt:372 · CaregiverDashboardViewModel.kt:276, :331 · DrugSafetyModels.kt:64, :184 | Tổng hai lần so snapshot P95 9,10 ms. F P95 1,56 ms. Seed có hai chỗ khởi tạo lazy riêng | P2 | Chuẩn hóa snapshot một lần và tái dùng chỉ mục quy tắc, rồi đo lại khi nhiều hoạt chất |
| Gemini chạm giới hạn hoặc đưa gợi ý cho tên chưa rõ | DrugSafetyService.kt:77 · IngredientNormalizer.kt:16 | POCO C P95 6.018,1 ms, không có trong loạt lưu thông thường | P2/P3 | Phân biệt hết thời gian và không nhận diện, giữ bước xác nhận nhãn cho tên mơ hồ |

P0 là rủi ro an toàn hoặc bỏ sót cảnh báo quan trọng. P1 là lưu bị chặn, trạng thái dễ hiểu nhầm hoặc chờ không hoàn thành trong ca thử. P2 là công việc dư/hiệu năng. P3 là tương tác giao diện. Với lỗi cửa sổ cảnh báo, dấu vết khoanh được khoảng cách từ trạng thái Compose đến nội dung hiển thị. Chưa có đủ chứng cứ để quy cho riêng một API hoặc phiên bản thư viện. [Trace tới Compose commit](../.gradle/cabinet-audit/results/avd-diagnostic/ui-major.json) · [Ảnh còn spinner sau 26 giây](../.gradle/cabinet-audit/results/avd-diagnostic/qa-major-timeout.png) · [Stack luồng main](../.gradle/cabinet-audit/results/avd-main-stack/ui-major.json)

## Bảng 6. Firestore và kết nối

Đếm lời gọi SDK trong cửa sổ đo và tài liệu nhận ở lớp ứng dụng. Listener ban đầu mở trước lúc bấm. SDK có thể tái dùng stream, phát snapshot từ cache hoặc phát lại toàn danh sách sau khi metadata đổi. Hai HTTP/2 stream quan sát ở proxy là hai luồng giao thức, số đọc tính phí của Firestore thật chưa đo.

| Thao tác hoặc tình huống | Số lần đọc | Số lần ghi | Thời gian | Vấn đề phát hiện |
| --- | --- | --- | --- | --- |
| Snapshot đã xác nhận, 77 lượt POCO | 0 get chủ động khi bấm, listener đã mở | 1 set/lượt | H P95 143,1 ms cho nhóm ấm | Dùng snapshot hiện hành. Snapshot lạc quan có thể chứa tài liệu trước ACK |
| Tủ rỗng chưa đồng bộ vào listener | 1 truy vấn trực tiếp, 0 tài liệu | 1 set | G 191,4 ms và H 85,0 ms | Phân biệt server xác nhận rỗng với chưa tải |
| Proxy không thêm trễ, ca lạnh trên POCO | 1 get, 0 tài liệu; 2 HTTP/2 stream quan sát được | 1 set | J 438,3 ms | Tách số lệnh SDK với số stream và tài liệu trả về |
| Proxy trễ 240 ms mỗi chiều | 1 get, 0 tài liệu | 1 set | G 1.622,1 ms, H 1.306,7 ms, J 2.937,8 ms | Vẫn lưu, đã vượt mốc 2 giây của ca đầu |
| Proxy mạng yếu, 550/750 ms theo chiều, 32 KiB/s | 1 get, 0 tài liệu | 1 set | G 4.143,3 ms, H 3.502,3 ms, J 7.656,4 ms | Đọc và ghi chiếm gần toàn bộ thời gian |
| Proxy trì hoãn phản hồi chiều về 2,1 giây mỗi khối | 1 get, 0 tài liệu | 1 set | G 6.490,8 ms, H 6.494,7 ms, J 12.997,4 ms | Tổng vượt 12 giây trong khi từng pha vẫn nằm trong giới hạn riêng |
| Ngắt mạng ở bước kiểm tra, tủ chỉ có cache | 1 thử truy vấn server | 0 | 8,1 ms tới lỗi | Giữ hoạt chất. Server vẫn có 1 thuốc lúc chưa lưu |
| Nối mạng rồi thử lại kiểm tra | Snapshot mới đã xác nhận | Thêm 1 | — | Server có 2 thuốc như dự kiến |
| Ngắt mạng ngay đầu bước ghi | Client khác đọc để xác minh | 1 mới sau khôi phục | 12.064,7 ms tới lỗi | Trước khôi phục 0 tài liệu, sau khôi phục 1. Thử nhiều lần với cùng nháp vẫn có 1 |
| Emulator từ chối quyền ghi | Snapshot rỗng đã xác nhận | 1 thử, 0 commit | 74,3 ms tới lỗi | Thông báo quyền truy cập, giữ hoạt chất |
| Client khác thêm thuốc trước khi kiểm tra | Listener nhận tủ mới | 0 cho nháp | — | ViewModel yêu cầu đối chiếu lại rồi trả MAJOR |
| Hai client cùng thêm sau khi đã xác minh tủ rỗng | Hai snapshot đều rỗng | 2 set, 2 ACK | — | Hai lần kiểm đều qua. Hai bản ghi cạnh tranh cùng tồn tại |

Ba mức trễ là điều kiện được tạo có kiểm soát ở proxy, dưới đường USB cả hai nền tảng vẫn dùng Firestore Emulator ở laptop. Tình huống offline dùng SDK disableNetwork ngay trước đọc xác minh hoặc ngay đầu bước ghi. Thông số này định vị pha timeout, không thay thế đo gói tin Wi-Fi ở nơi người dùng gặp lỗi. Smoke test ở Firebase thật cho thấy lần đọc kiểm tra hoạt động. Quyền quản trị để xem quota, rules, chỉ số truy vấn và vùng đặt cơ sở dữ liệu chưa được xác minh. [Log đọc Firebase thật](../.gradle/cabinet-audit/emulator-cloud-read.log) · [Tài liệu Firebase Source.SERVER và ghi cục bộ](https://firebase.google.com/docs/reference/android/com/google/firebase/firestore/Source) · [Log bộ đếm proxy](../.gradle/cabinet-audit/transport.out)

## Kiểm tra cảnh báo nghiêm trọng và đồng bộ

- **Cảnh báo trong engine.** Unit test của báo cáo chặn thao tác trước 6.000 ms, trước khi xem hết hoặc chưa tự tick. Kịch bản Firebase có hai thuốc hiện hữu ở test ViewModel trả MAJOR và không thêm thuốc nếu gọi lưu với xác nhận rỗng. Tổng unit test 79/79.
- **Cảnh báo trực tiếp trên UI.** Ca Aspirin khi đã có Warfarin giữ hộp thoại **Đang kiểm tra hoạt chất** ở mẫu 9 giây trên POCO và giả lập. Chạy lại trên giả lập với hạn quan sát 26 giây tái hiện tương tự. Ca nhập tên thuốc đúng như ảnh và điền `Bilomag` vào ô hoạt chất cũng kẹt ở bước chuyển kết quả khi tủ trên giả lập đã có Betaserc. Hai tình huống cùng đi vào nhánh có báo cáo cần xem trước khi ghi. Khoảng chờ xảy ra trước khi người dùng nhìn thấy kết quả. [Ca Bilomag qua UI](../.gradle/cabinet-audit/bilomag-ui.log)
- **Kiểm tra điều kiện khi mở trực tiếp màn cảnh báo bằng fixture QA.** Composable gốc hiển thị tiêu đề lớn màu đỏ, cả hai tên thuốc, hai hoạt chất và nội dung nguy cơ. Nút xác nhận bị khóa lúc mở và sau khi cuộn hết nếu chưa tự đánh dấu. Ô xác nhận ban đầu bỏ trống. Tự đánh dấu trước khi hết giờ vẫn chưa mở được nút. Nút mở sau 6.477,4 ms tính từ commit báo cáo. Tủ có một thuốc trước xác nhận và hai thuốc sau xác nhận hợp lệ. [Ảnh cảnh báo](../.gradle/cabinet-audit/qa-major-success-fixture.png) · [Kết quả fixture và xác nhận ghi](../.gradle/cabinet-audit/warning-fixture-ui.log)
- **Thử thao tác trên luồng đang kẹt.** Năm lần bấm tiếp không được chấp nhận. Trong phiên giả lập này, lần lượt chuyển ra Home và mở app lại, xoay màn hình, rồi bấm Back đều giữ số tài liệu trên server ở một. Xoay màn hình đưa giao diện về trang theo dõi và làm mất màn nhập đang mở. Chưa xác minh chuỗi thao tác này sau khi cảnh báo đã hiển thị trong luồng thật vì lỗi chuyển màn chặn đường vào cảnh báo. [Log bấm liên tục](../.gradle/cabinet-audit/warning-navigation.log) · [Số tài liệu trên server](../.gradle/cabinet-audit/warning-navigation/results.json) · [Ảnh sau khi xoay](../.gradle/cabinet-audit/warning-navigation/rotate.png)
- **Đồng bộ giữa hai APK thật trên POCO.** Xác minh cả nội dung Room và báo thức đã được AlarmManager lập cho mốc 20:00 ngày 16/12 và 08:00 ngày 17/12, cùng 19:30 và 07:30 nhắc trước. Kết thúc phép thử trước lúc chuông đến hạn. [Sự kiện hai vai trò](../.gradle/cabinet-audit/results/poco/ui-parent-sync.json) · [Room và AlarmManager ở bản Bố mẹ](../.gradle/cabinet-audit/results/poco/parent-room-alarms.json)

Hai bản QA trên POCO đã được đặt lại cùng tủ thử Betaserc sau các ca độc lập. Mở lại bản Con cái đã thấy thuốc trong tủ. Firestore Emulator và đường USB 8898 vẫn phục vụ hai bản này để thử thủ công khi cáp còn kết nối. [Log mở lại sau khi ghép về tủ thử](../.gradle/cabinet-audit/poco-ready-reopen.log)

## Kết luận theo 12 câu hỏi

1. **Nguyên nhân chậm.** Khi tủ đã đồng bộ, ACK ghi chiếm phần lớn thời gian. Khi phải xác nhận từ xa, đọc server rồi ghi là hai phần nối tiếp và bị kéo dài theo kết nối. Một nhánh UI báo cáo có thể giữ spinner dù backend và engine đã trả kết quả.
2. **Vì sao thuốc đầu vẫn thất bại.** Màn hình thấy danh sách trống chưa đủ chứng minh tủ rỗng trên server. App phải xác nhận snapshot. Mất mạng, quyền ghi bị từ chối và timeout ACK vẫn có thể chặn thuốc đầu tiên.
3. **Firebase của dự án có vấn đề không.** Lượt đọc có kiểm soát trên Firebase thật qua được. Chưa có bằng chứng quota hết, truy vấn sản xuất chậm hay server quá tải. Các thời gian đọc/ghi trong bảng lấy từ Firestore Emulator.
4. **Gemini có làm chậm không.** Không xuất hiện trong loạt chuẩn có dữ liệu local. Nếu người dùng yêu cầu AI, P95 quan sát trên POCO là 6.018,1 ms, vượt mục tiêu 5 giây.
5. **Room có làm chậm không.** D có P95 4,58 ms ở lượt ấm, tối đa 28,17 ms ở các lượt đầu POCO. Room đóng góp vào thời gian mở hộp thoại nhưng không trội so với ACK khi lưu hoặc mạng chậm.
6. **Có thao tác dư không.** Truy vấn Room toàn mã tủ, lưu lại tất cả hồ sơ và chuẩn hóa tủ lặp. Bộ dữ liệu seed có hai lazy riêng. Chỉ mục cặp được dựng lại mỗi lượt. 77 lượt ổn định ghi nhận 0 get máy chủ chủ động ở nút lưu và chỉ một lần set/lượt. Không thấy gate chờ toàn bộ lượt ghi Firebase khác trong mã hiện tại.
7. **Nhận diện chính xác đến đâu.** 11/11 tên chuẩn, 16/18 mẫu mở rộng có công thức xác định. Hai biến thể dấu cách/gạch ngang của Betaserc chưa tự nhận diện. Chuỗi giống tên thương mại chưa rõ vẫn cần xác thực tốt hơn ở ô nhập.
8. **Có bỏ sót tương tác nguy hiểm không.** Có. Bốn lượt tương tác tham chiếu thiếu cảnh báo đặc hiệu. Ca đồng thời Warfarin–Aspirin còn vượt được hai lần kiểm tra riêng vì hai client cùng nhìn snapshot rỗng.
9. **Pha tốn nhất.** H khi kết nối ổn định. G cộng H khi chưa có snapshot server hoặc kết nối chậm. Khi chỉ nhìn spinner mà G và F đã kết thúc, cần kiểm tra luồng hiển thị kết quả.
10. **Mức tối ưu có căn cứ.** Trong thiết lập USB với Firestore Emulator, P95 kiểm tra/lưu ổn định đạt 175 ms, ca Betaserc UI đạt 151 ms đến ACK và 313 ms đến thẻ đọc được. Mạng yếu mô phỏng đạt 7,66 giây. Chưa có căn cứ hứa một mức cụ thể với Firestore sản xuất.
11. **File cần chỉnh.** DrugInteractionSeed.kt và DrugSafetyModels.kt cho độ phủ; FirestoreRepository.kt và CaregiverDashboardViewModel.kt cho nhất quán ghi và ACK; MedicineSafetyDialog.kt và MainActivity.kt cho cảnh báo; DrugSafetyService.kt và DrugSafetyDao.kt cho Room và tra quy tắc.
12. **Ưu tiên.** Xử lý P0 về ghi đồng thời và quy tắc thiếu. Sau đó xử lý P1 chuyển màn hình cảnh báo và trạng thái ACK tới muộn. Tối ưu P2/P3 theo số đo sau khi hai luồng an toàn được kiểm lại.

## Số liệu và cách tái lập

- [Mẫu hiệu năng](../.gradle/cabinet-audit/performance-samples.csv) · [Thống kê đủ pha và cỡ tủ](../.gradle/cabinet-audit/performance-statistics.csv)
- [Kết quả concurrency](../.gradle/cabinet-audit/results/poco/concurrent.json) · [Các ca mất mạng và thử lại](../.gradle/cabinet-audit/results/poco/network.json) · [Từ chối quyền ghi](../.gradle/cabinet-audit/results/poco/denied.json)
- [Công cụ chạy audit](../.gradle/cabinet-audit/run_audit.py) · [Instrumentation](../.gradle/cabinet-audit/project/app/src/androidTest/java/com/example/mediremind/CabinetAudit.kt) · [Công cụ điều khiển UI](../.gradle/cabinet-audit/project/app/src/androidTest/java/com/example/mediremind/CabinetAuditUi.kt)

## Kiểm tra lại sau khắc phục

Các bảng phía trên ghi kết quả trước khi sửa. Đợt này dùng cùng phương pháp đo và tủ tổng hợp qua Firestore Emulator để xác minh những đường xử lý đã thay đổi.

- **Ca Bilomag trên POCO.** Nhập cùng chuỗi tên trong ảnh, thay ô hoạt chất bằng `Bilomag` rồi bấm **Kiểm tra và lưu**. Giao diện chuyển sang báo cáo thiếu dữ liệu tương tác cho cao lá bạch quả. Compose commit báo cáo sau **112,9 ms** ở lượt kiểm tra cuối. Tủ có một bản ghi trước xác nhận và hai bản ghi sau khi bấm **Lưu vào tủ thuốc**. [Log giao diện Bilomag](../.gradle/cabinet-audit/results/poco-final/ui-bilomag.log)
- **Cảnh báo nghiêm trọng trên POCO.** Màn hình hiện cả hai tên thuốc, hoạt chất và nguy cơ. Nút xác nhận bị khóa lúc mở và sau khi cuộn hết nếu ô xác nhận vẫn trống. Người thử tự tích ô và tiếp tục chờ cho đến khi nút mở. Từ lúc Compose commit báo cáo đến khi nút mở là 6.170,6 ms. Bốn lần bấm sớm đều bị chặn. Tủ có một thuốc trước xác nhận và hai thuốc sau xác nhận hợp lệ. [Log luồng cảnh báo trên POCO](../.gradle/cabinet-audit/results/poco-final/ui-major.log) · [Ảnh trên POCO](../.gradle/cabinet-audit/results/poco-final/qa-major-warning.png)
- **Điều hướng trong lúc cảnh báo.** Trên giả lập, bấm **Quay lại**, xoay màn hình và chuyển ra Home rồi quay lại đều giữ tủ ở một thuốc đến khi người thử xác nhận hợp lệ. Sau khi xoay, app rời màn nhập và người thử phải mở lại biểu mẫu. Khi chuyển ra Home rồi quay lại, cảnh báo vẫn hiển thị và ô xác nhận vẫn chưa tích. [Log kiểm tra điều hướng](../.gradle/cabinet-audit/results/avd-final/major-navigation.log)
- **Ghi đồng thời.** Mỗi tủ có một phiên bản được đọc cùng ảnh chụp Firestore của tủ. Giao dịch kiểm tra phiên bản này và ghi thuốc cùng phiên bản mới. Hai SDK cùng đến bước ghi ở cả ca trùng Betaserc và ca Warfarin–Aspirin trên POCO. Mỗi ca chỉ ghi một tài liệu thuốc. Phiên còn lại giữ dữ liệu nhập, nhận tủ mới và hiện cảnh báo tương ứng sau khi đối chiếu lại. [Hai ca trên POCO](../.gradle/cabinet-audit/results/poco-followup/concurrent.json) · [Giao dịch Firestore](https://firebase.google.com/docs/firestore/manage-data/transactions)
- **Xác nhận ghi đến muộn.** Công cụ QA trì hoãn chuyển kết quả ghi từ SDK tới ViewModel thêm 15 giây. POCO hiện thông báo đang chờ máy chủ xác nhận, khóa nút lưu lại và tự hoàn tất khi nhận kết quả của cùng giao dịch. Trong lượt Firestore Emulator từ chối ghi, app báo lỗi quyền, giữ hoạt chất và tủ vẫn rỗng. [Kết quả trì hoãn ACK](../.gradle/cabinet-audit/results/poco-final/delayed-ack.log) · [Ca từ chối quyền](../.gradle/cabinet-audit/results/poco-final/denied.log)
- **Đồng bộ giữa hai bản QA trên POCO.** Betaserc xuất hiện trong Room của bản Bố mẹ sau **54,5 ms** tính từ xác nhận ghi hoặc **218,3 ms** tính từ lúc bấm lưu ở bản Con cái. Đã đối chiếu hoạt chất, liều thử và lịch 08:00, 20:00. AlarmManager đã đăng ký hai giờ uống và hai mốc nhắc trước 30 phút. Lượt thử xác minh việc đăng ký lịch. [Trace hai vai trò](../.gradle/cabinet-audit/results/poco-final/ui-parent-sync.json) · [Room và lịch nhắc](../.gradle/cabinet-audit/results/poco-final/parent-room-alarms.json)
- **Độ chính xác trong tập thử.** 28/28 lượt có tương tác tham chiếu và 4/4 lượt trùng được nhận diện trong 38 lượt kiểm tra. Hai chiều của Warfarin–miconazole và Sertraline–Linezolid đều trả cảnh báo nghiêm trọng. Cảnh báo miconazole yêu cầu kiểm tra dạng dùng và nêu riêng thông tin về gel dùng trong miệng. Cả 18/18 mẫu mở rộng có công thức được xác định đều có gợi ý đúng. `Panadol` thiếu tên biến thể yêu cầu nhập hoạt chất theo nhãn. [Kết quả tập thử](../.gradle/cabinet-audit/results/poco-followup/clinical.json) · [MHRA về miconazole](https://www.gov.uk/drug-safety-update/miconazole-daktarin-over-the-counter-oral-gel-contraindicated-in-patients-taking-warfarin) · [Nhãn FDA về linezolid](https://www.accessdata.fda.gov/drugsatfda_docs/label/2024/206473s010lbl.pdf#page=6)
- **Ghi, đọc lại và mất mạng.** Bản ứng dụng gốc đã build qua 82 unit test. Bộ thử Android trên giả lập xác nhận thêm Betaserc, đọc lại, đối chiếu Bilomag, làm mới khi tủ thay đổi, thử lại sau khi khôi phục mạng và chặn ghi cạnh tranh. Lượt lạnh khởi đầu SDK của bộ thử này mất 5.450 ms, vẫn vượt mục tiêu 2 giây. [Log bộ thử Android](../.gradle/cabinet-audit/results/avd-followup/root-cabinet-smoke.log) · [Lượt đọc Firestore thật bằng mã thử](../.gradle/cabinet-audit/results/avd-followup/root-firebase-read.log)

| Thời gian trên POCO qua USB đến Firestore Emulator | Trước sửa | Sau sửa |
| --- | ---: | ---: |
| Mở hộp thoại trong ca Betaserc qua UI | 190,9 ms | 164,5 ms |
| Bấm kiểm tra đến xác nhận ghi trong ca Betaserc qua UI | 151,1 ms | 164,4 ms |
| Bấm kiểm tra đến khi thẻ Betaserc đọc được qua UI | 313,5 ms | 385,7 ms |
| Tủ trống chưa đồng bộ, mẫu lạnh đến xác nhận ghi | 284,8 ms | 249,8 ms |
| P95 đến xác nhận ghi, 70 lượt sau lượt đầu | 175,0 ms | 262,2 ms |
| Tỷ lệ lưu thành công ở các cỡ 0, 1, 5, 10, 20, 50 và 100 | 77/77 | 77/77 |

P95 lưu thường tăng **87,2 ms** trong lần đo lại và vẫn đạt ngưỡng 3 giây. Giao dịch thêm một lượt đọc tài liệu phiên bản và ghi nguyên tử hai tài liệu. Cả 70 lượt ấm dùng tủ đã đồng bộ, với 0 truy vấn tải lại tủ chủ động và 0 lần gọi Gemini. Hai mẫu UI là phép đo đơn lẻ. [Thống kê A–J theo cỡ tủ sau sửa](../.gradle/cabinet-audit/results/poco-followup/performance-statistics.csv) · [Ca Betaserc trên UI](../.gradle/cabinet-audit/results/poco-final/ui-first.json) · [Ca lạnh trên POCO](../.gradle/cabinet-audit/results/poco-followup/cold.json)

Firestore thật đã qua lượt đọc thử với truy vấn mới và mã tổng hợp. Quyền ghi tài liệu phiên bản theo Rules trên Firebase thật vẫn cần xác minh trước khi phát hành. Kết quả kiểm tra ghi đồng thời áp dụng cho các phiên chạy luồng giao dịch mới. Các bản cũ dùng thao tác ghi độc lập có thể bỏ qua kiểm tra phiên bản.
