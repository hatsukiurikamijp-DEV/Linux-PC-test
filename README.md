# UrikamiOS + MikuOS

Một desktop Linux (Debian ARM64 + KDE Plasma) chạy **bên trong Android**, không root, có hai bộ giao diện chuyển qua lại trong cùng môi trường:

| | UrikamiOS | MikuOS |
|---|---|---|
| Phong cách | Thanh tác vụ dưới, nút Start trái, khay hệ thống và đồng hồ phải | Dock nổi ở giữa, nút Start dạng sóng âm |
| Màu | Hổ phách trên nền tối | Xanh ngọc và hồng |
| Desktop | KDE Plasma tùy biến riêng | KDE Plasma tùy biến riêng |

> Đây không phải hệ điều hành thay Android hoặc máy ảo có quyền điều khiển toàn bộ phần cứng. Android vẫn giữ kernel và quản lý phần cứng; Linux chạy trong Termux/proot và xuất hình qua Termux:X11.

## Yêu cầu

- Android ARM64; khuyến nghị RAM từ 6 GB và dung lượng trống từ 8 GB.
- Cài ứng dụng Termux từ F-Droid hoặc GitHub (không dùng bản Google Play).
- Cài riêng APK **Termux:X11** từ [releases chính thức](https://github.com/termux/termux-x11/releases). Ứng dụng Android này là bắt buộc; trình cài sẽ tự cài gói companion `termux-x11-nightly` trong Termux.
- Bàn phím/chuột Bluetooth hoặc USB nếu muốn dùng desktop thoải mái.

## Cài đặt từ nhánh phát triển

Repository hiện private. Trong Termux:

```bash
pkg update -y
pkg install -y gh
gh auth login
gh repo clone BaoGiaHeo/PC-Test-Linux -- --branch feature/urikami-hybrid-plasma
cd PC-Test-Linux
bash install.sh --os both
```

Nếu repository được chuyển sang public, có thể dùng `git clone` thay cho GitHub CLI. App không lưu hoặc nhúng GitHub token; với repo private, hãy đăng nhập `gh auth login` trong Termux trước khi dùng nút Cài.

Tùy chọn:

```bash
bash install.sh --os urikami       # chỉ UrikamiOS
bash install.sh --os miku          # chỉ MikuOS
bash install.sh --os both --default miku
bash install.sh --gpu virgl|zink|software
bash install.sh --gaming            # Box64 + Wine thử nghiệm
bash install.sh --dry-run           # chỉ in lệnh, không cài
```

Cài lần đầu tải Debian và KDE Plasma; thời gian tùy mạng và thiết bị. Khi cập nhật, installer triển khai source qua thư mục staging và giữ bản dự phòng cho tới khi setup Debian hoàn tất; nếu setup lỗi, nó thử khôi phục source trước đó.

## Dùng hằng ngày

`urikami-doctor` kiểm tra dung lượng, Termux:X11, quyền RUN_COMMAND và khả năng đăng nhập Debian/KDE trước khi mở desktop.

```bash
urikami-doctor
urikami-start
urikami-stop
```

Chuyển giao diện trong menu KDE → Cài đặt → Chuyển OS, hoặc `urikami-switch --to urikami|miku`.

## Android app

Ứng dụng Kotlin cung cấp:
- Nhận diện thiết bị, SoC, RAM và trạng thái mạng Wi-Fi/di động do Android cung cấp.
- Cài Debian + KDE Plasma qua Termux; mở/dừng desktop và chạy doctor.
- Dò thiết bị USB HID, nhận diện vendor ID Elgato Stream Deck và xin quyền USB theo từng thiết bị.
- Mở DroidDeck nếu ứng dụng đó đã cài riêng.

Android quản lý Wi-Fi/Bluetooth/USB; Debian dùng mạng do Android chia sẻ. USB discovery và cấp quyền không đồng nghĩa đã có driver đầy đủ cho nút/LCD Stream Deck.

## Hiệu năng và gaming

- `urikami-bench` đo CPU, RAM, lưu trữ và GPU trong giới hạn Android/proot. Benchmark không mở khóa phần cứng và không giả mạo điểm AnTuTu.
- `urikami-perf status|env|boost` xem trạng thái và biến môi trường. Chỉnh governor chỉ có hiệu lực khi thiết bị có root và kernel cho phép.
- GPU mặc định dùng VirGL nếu tương thích; software rendering là phương án dự phòng. `--gpu zink` cài thêm gói Zink từ TUR và yêu cầu Vulkan driver phù hợp. Tăng tốc thực tế phụ thuộc driver Android, GPU và Mesa.
- `--gaming` cài Box64 + Wine thử nghiệm. Proton/Steam/FEX chưa được tích hợp tự động; ứng dụng Windows x86/x64 không được bảo đảm chạy trên ARM64.

## GitHub Actions / APK

Workflow `Build UrikamiOS APK` chạy khi push vào nhánh `main` hoặc `feature/**`, khi mở Pull Request vào `main`, và khi được chạy thủ công. Workflow kiểm tra script, tạo wallpaper từ SVG, biên dịch APK debug và upload artifact kèm SHA-256. APK debug chỉ dành cho thử nghiệm; bản phát hành cần signing key riêng lưu trong GitHub Secrets.

**Trạng thái:** chưa có APK đã biên dịch được xác thực. Cả workflow build đầy đủ và workflow chẩn đoán tối giản đều tạo job nhưng không được GitHub cấp runner (`runner_id=0`, không có step/log). Đây là lỗi cấp runner/Actions trước khi mã nguồn được chạy, chưa phải kết quả kiểm tra Gradle.

## Giới hạn còn lại

- Chưa kiểm thử trên Android thật; KDE/X11/GPU có thể cần tinh chỉnh theo từng hãng máy.
- Stream Deck mới có dò USB HID và xin quyền Android; điều khiển nút, LCD, profile và phản hồi hai chiều cần triển khai protocol theo model.
- Proton/FEX chưa tự cài theo GPU; cần kiểm tra ABI, Vulkan, driver và lớp dịch lệnh trước khi triển khai.
- Benchmark không tự ép xung, bỏ giới hạn nhiệt hoặc tăng hiệu năng vật lý của điện thoại.

## DroidDeck và giấy phép

DroidDeck là dự án bên thứ ba; gói nguồn được cung cấp ghi nhận GPL-3.0. UrikamiOS chỉ dùng nó làm nguồn tham khảo/ứng dụng tùy chọn, không đóng gói mã nguồn hoặc binary DroidDeck trong APK này. Nếu tích hợp mã GPL-3.0 trong tương lai, phải tuân thủ giấy phép, thông báo bản quyền và nghĩa vụ cung cấp mã nguồn tương ứng. Xem `THIRD_PARTY_NOTICES.md`.
