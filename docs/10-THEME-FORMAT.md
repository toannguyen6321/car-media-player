# 10 — Định dạng file theme (format 2)

Theme đổi màu và ảnh nền của app mà không cần cài lại app (CAR-13, quyết định người dùng 2026-12-28). Theme được làm bằng công cụ bên ngoài (trình soạn JSON, phần mềm ảnh), nén thành file **.zip** rồi nhập vào app tại **Cài đặt › Hiển thị › Theme › Nhập theme…**. App không có công cụ tạo theme.

**Hướng dẫn từng bước** cho người làm theme: [`docs/themes/README.md`](themes/README.md) (bản HTML có ô màu xem trước: [`docs/themes/huong-dan.html`](themes/huong-dan.html)). File này là quy định đầy đủ của định dạng.

**Mẫu:** [`docs/themes/theme-mau.zip`](themes/theme-mau.zip) (theme "Đại dương", nhập thử được ngay) và thư mục [`docs/themes/theme-mau/`](themes/theme-mau/) là nội dung đã giải nén của nó: `theme.json` có **đủ mọi khoá**, cả biến thể Tối và Sáng, kèm `hero.jpg` và `background.jpg`. Muốn làm theme mới: chép thư mục này, đổi `id` + `name`, sửa màu/ảnh, nén lại thành `.zip`.

**12 theme có sẵn dạng file:** [`docs/themes/co-san/`](themes/co-san/) có `<id>.zip` + thư mục `<id>/theme.json` cho từng theme có sẵn: Tối/Sáng ghi **đủ mọi màu và ô Home**, 10 theme có ảnh = đúng file trong APK (zip kèm ảnh). Unit test `BuiltInThemesExportTest` kiểm tra file luôn khớp app. Dùng làm điểm bắt đầu để sửa một theme có sẵn.

## Theme có sẵn trong app

12 theme có sẵn (không xóa được, không cần file): **Tối** (`dark`, mặc định) và **Sáng** (`light`) là hai bảng màu cố định của app. Từ 1.0.12 (quyết định người dùng 2026-12-29) **mọi file theme `.zip` trong `design_UI/themes/v2` là theme mặc định của APK**: lúc build, task Gradle `bundleThemes` giải nén từng zip vào APK (`assets/themes/<id>/`: `theme.json` + ảnh, ảnh đọc thẳng từ APK, không chép ra). Thêm/sửa zip trong thư mục đó rồi build lại là thêm/cập nhật theme mặc định; build báo lỗi nếu zip thiếu `theme.json`, `id` sai hoặc hai zip trùng `id`. Hiện có mười theme: **Bình minh** (`sunrise`), **Hoàng hôn** (`sunset`), **Mùa xuân** (`spring`), **Mùa hè** (`summer`), **Mùa thu** (`autumn`), **Mùa đông** (`winter`) — thay các bản chỉ có màu trước đây — và **Tết Việt** (`vietnamese-tet`), **Tranh Đông Hồ** (`dong-ho`), **Diamond Cave** (`diamond-cave`), **KP Demon Hunters** (`kp-demon-hunters`). Mỗi theme có cả bản Tối và Sáng, chế độ **Tối / Sáng / Tự động** chọn bản (Tự động = tối vào ban đêm). Tên hiển thị lấy từ `name`/`name_vi` trong `theme.json`.

**Sửa (ghi đè) theme có sẵn** (quyết định người dùng 2026-12-29): nhập file có `id` trùng một theme có sẵn (ví dụ sửa `co-san/autumn/theme.json`, giữ `"id": "autumn"`, nén lại) → app hỏi trước, rồi dòng theme có sẵn đó dùng màu/ảnh của file (ghi "Đã thay bằng “tên trong file” vX"), vẫn đúng chỗ trong danh sách, không thêm dòng mới. Nút **Khôi phục gốc** trên dòng đó xóa bản đã nhập, theme quay về màu gốc và vẫn được chọn. Nhập lại cùng `id` = thay bản sửa trước. Sao lưu chỉ lưu `id`, nên khôi phục trên máy khác sẽ hiện bản gốc cho tới khi nhập lại file sửa.

## 1. File

- File **.zip** (chỉ nhận đuôi `.zip`).
- `theme.json` nằm ở **gốc zip**, hoặc trong **đúng một thư mục con** (khi nén cả thư mục trên Windows, zip thường có dạng `ten-thu-muc/theme.json`).
- Ảnh: PNG, JPG/JPEG hoặc WebP, đường dẫn tương đối tính từ thư mục chứa `theme.json` (vd. `hero.jpg`, `img/bg.png`). Không dùng `..`, đường dẫn tuyệt đối hay ổ đĩa (`C:`).
- Giới hạn: cả zip ≤ **10 MB**, mỗi ảnh ≤ **4 MB**, `theme.json` ≤ 256 KB, tối đa 200 mục trong zip. Ảnh rộng hơn **1920 px** được app thu nhỏ khi nhập (giữ tỷ lệ).
- Các file khác trong zip (README, file thiết kế…) được bỏ qua.

Tạo zip trên Windows: chọn `theme.json` + các ảnh → chuột phải › *Send to › Compressed (zipped) folder*. (Nén cả thư mục cũng được.)

## 2. `theme.json`

```json
{
  "format": 2,
  "id": "xanh-bien",
  "name": "Ocean Blue",
  "name_vi": "Xanh biển",
  "author": "Toàn",
  "version": "1.0",
  "dark":  { "background": { … }, "surfaces": { … }, "colors": { … }, "homeTiles": { … }, "heroGradient": [ … ], "images": { … } },
  "light": { "…": "cùng cấu trúc như dark" }
}
```

| Khoá | Bắt buộc | Ý nghĩa |
|---|---|---|
| `format` | có | Số nguyên, hiện là `2`. File `1` cũ vẫn nhập được (xem [Theme cũ](#theme-cũ-format-1)). Lớn hơn mức app hiểu thì app từ chối và báo cần cập nhật app. |
| `id` | có | Định danh: chữ thường `a–z`, số, dấu `-`, dài 3–40 ký tự, khác `default`. Trùng `id` theme có sẵn (`dark`, `light`, `sunrise`, `sunset`, `spring`, `summer`, `autumn`, `winter`, `vietnamese-tet`, `dong-ho`, `diamond-cave`, `kp-demon-hunters`) = **ghi đè** theme có sẵn đó (xem trên); trùng `id` theme đã nhập = **thay thế** (cập nhật) theme đó. Muốn có theme riêng bên cạnh theme có sẵn thì đặt `id` mới. |
| `name` | có | Tên hiển thị (tối đa 60 ký tự). |
| `name_vi` | không | Tên khi app ở tiếng Việt. |
| `author`, `version` | không | Hiện dưới tên theme; `version` hiện trong hộp thoại thay thế. |
| `dark`, `light` | ít nhất một | Hai biến thể. Có đủ cả hai thì chế độ **Tối / Sáng / Tự động** chọn biến thể; chỉ có một thì dùng biến thể đó ở mọi chế độ. |

**Mọi mục trong biến thể đều tuỳ chọn**: thiếu mục nào thì lấy giá trị của theme có sẵn **Tối** (cho biến thể `dark`) hoặc **Sáng** (cho biến thể `light`), xem cột "Mặc định" bên dưới. Theme nhỏ nhất:

```json
{ "format": 2, "id": "vang", "name": "Gold", "dark": { "colors": { "primary": "#E0B030" } } }
```

Khoá lạ bị bỏ qua (để định dạng sau thêm mục mới không làm hỏng bản app cũ).

### Mã màu
`"#RRGGBB"` hoặc `"#AARRGGBB"` (AA = độ mờ, `FF` = đặc), không phân biệt hoa thường. Ví dụ `"#397FF0"`, `"#80000000"` (đen mờ 50%).

### `background` — nền màn hình

```json
"dark": {
  "background": { "color": "#1A2025", "image": "background.webp", "imageOpacity": 1.0 },
  "surfaces": {
    "item":    { "color": "#252D32", "opacity": 0.80 },
    "panel":   { "color": "#252D32", "opacity": 0.85 },
    "bar":     { "color": "#252D32", "opacity": 0.88 },
    "control": { "color": "#343B43", "opacity": 0.90 }
  }
}
```

| Khoá trong `background` | Ý nghĩa | Khi bỏ trống |
|---|---|---|
| `color` | Màu nền màn hình và thanh hệ thống | Màu nền của theme Tối/Sáng |
| `gradient` | 2–5 màu, từ trên xuống dưới, vẽ trên `color` | Không có |
| `image` | Ảnh nền màn **Danh sách** và các màn **Quản lý**, cắt cho vừa màn hình, nên dùng 1920×1080. **Không** dùng ở màn Phát, Lái xe, màn hình chờ. | Không có |
| `imageOpacity` | Độ rõ của ảnh, `0`–`1`. `1` = ảnh hiện nguyên, nhỏ hơn thì màu nền lộ ra | `1` |

Thứ tự vẽ: `color` → `gradient` → `image`. App **không phủ gì lên ảnh**; chữ đọc được nhờ `surfaces`. `background.color` được ưu tiên hơn `colors.background`.

### `surfaces` — nền của các lớp phía trên

| Khoá trong `surfaces` | Dùng cho | Theme có ảnh nền | Theme chỉ có màu |
|---|---|---|---|
| `item` | Mọi thứ nằm **trực tiếp trên nền**: thẻ/dòng bài hát, menu trái (một tấm chung), logo, nhóm nút + đồng hồ, tiêu đề và thông báo | `0.80` | `0` (trong suốt) |
| `panel` | Khung nội dung (Cài đặt, Thư viện, Playlist…) | `0.85` | `1` |
| `bar` | Thanh phát ở cuối màn hình | `0.88` | `1` |
| `control` | Nút thường, tab, ô tìm kiếm, đầu bảng | `0.90` | `1` |

- Mỗi lớp có `color` (bỏ trống = `surface`, riêng `control` = `surfaceHigh`) và `opacity` từ `0` (trong suốt) đến `1` (đặc).
- Chỉ **nền** trong suốt; chữ, icon, ảnh bìa luôn đặc. Khoảng đệm quanh chữ do app đặt sẵn, giống nhau ở mọi theme.
- Dòng nằm trong khung không có thêm nền riêng: giữa ảnh và chữ chỉ có một lớp mờ.
- Bài đang phát / mục đang chọn = nền item + `primary` 22%.
- Menu sổ xuống, hộp thoại, bàn phím luôn **đặc**, dùng `surface` / `surfaceHigh`.

### `colors`

| Khoá | Mặc định (Tối) | Mặc định (Sáng) | Dùng ở đâu |
|---|---|---|---|
| `background` | `#10141C` | `#EEF2F8` | Nền màn hình, thanh hệ thống. Nền sáng (độ sáng > 50%) thì icon thanh hệ thống chuyển màu tối. |
| `surface` | `#1B2330` | `#FFFFFF` | Thẻ, khung, bảng (Cài đặt, danh sách…). |
| `surfaceHigh` | `#232D3D` | `#E3E9F2` | Nút thường, menu sổ xuống, hộp thoại, dòng đang chọn nhẹ. |
| `border` | `#2E3A4D` | `#CBD4E1` | Viền, đường kẻ, rãnh thanh tua. |
| `primary` | `#397FF0` | `#2F6FE0` | Nút chính, tab/mục đang chọn, thanh tua đã phát. |
| `onPrimary` | `#FFFFFF` | `#FFFFFF` | Chữ/icon trên nền `primary`. Đổi sang màu tối nếu `primary` là màu sáng (vàng, cam nhạt…). |
| `active` | `#6EB6FF` | `#1A5BC8` | Bài đang phát, mục đang chọn trong menu, viền và con trỏ ô tìm kiếm. |
| `text` | `#F3F6FC` | `#121826` | Chữ chính, icon. |
| `textSecondary` | `#98A5B8` | `#556070` | Chữ phụ (thời lượng, mô tả, dòng thứ hai). |
| `favorite` | `#F16C83` | `#D9405A` | Tim yêu thích. |
| `success` | `#4FC08D` | `#23845A` | Thông báo thành công, file lossless. |
| `warning` | `#F1B46C` | `#A86400` | Cảnh báo, thông báo lỗi nhập. |
| `error` | `#F26D6D` | `#C93A3A` | Nút xoá, lỗi. |
| `folder` | `#F1C14E` | `#F1C14E` | Icon thư mục (Thư mục, Quản lý tệp). |
| `videoFile` | `#B18CFF` | `#B18CFF` | Nhãn đuôi file video (MP4, MKV…) trong Quản lý tệp. |

### `homeTiles` — 6 ô trên màn Home (màn Quản lý)
Mỗi ô là mảng `[từ, đến]` (gradient trái → phải) hoặc `[màu]` (một màu). Chữ/icon trên ô luôn trắng.

| Khoá | Ô | Mặc định |
|---|---|---|
| `allMedia` | Tất cả Media | `["#3B5FD9", "#2A3F94"]` |
| `video` | Video | `["#D9475F", "#8E2A44"]` |
| `audio` | Âm thanh | `["#2FA35A", "#1C6B3D"]` |
| `favorites` | Yêu thích | `["#E08A2B", "#9C5513"]` |
| `playlists` | Playlist | `["#8E4BD9", "#5B2A99"]` |
| `stats` | Thống kê | `["#2A9FB0", "#176675"]` |

### `heroGradient`
Nền khung lớn đầu màn Home khi theme không có ảnh `hero`: mảng 2–5 màu, trên → dưới. Mặc định `["#1D2A5C", "#6B3A7A", "#D9774A"]`. Khi theme đặt `heroGradient`, đồi và đường vẽ trang trí chuyển sang đen mờ để hợp mọi màu.

### `images`

| Khoá | Ý nghĩa |
|---|---|
| `hero` | Ảnh khung lớn đầu màn Home (thay gradient và hình đồi). Ảnh được cắt cho vừa khung (giữ tỷ lệ, không méo); khung rất rộng và thấp (trên màn 1920×1080 khoảng 1550×160 px), nên đặt phần quan trọng ở dải giữa ảnh. App phủ một dải tối bên trái để chữ trắng đọc được. |

Ảnh hỏng hoặc thiếu file → app từ chối khi nhập. Ảnh nền đặt ở `background.image`.

### Theme cũ (format 1)

File `format: 1` vẫn nhập được và theme đã cài vẫn chạy, nhưng hiển thị theo quy tắc mới: `images.background` = `background.image` ở độ rõ `1`, `backgroundDim` **bị bỏ qua**, `surfaces` lấy mặc định. Nên chuyển sang format 2 để chỉnh từng lớp. App 1.0.11 trở về trước không nhập được format 2 (báo cần cập nhật app).

## 3. Kiểm tra khi nhập

**Từ chối** (báo lỗi, không lưu gì): tên file không có đuôi `.zip`, không phải zip, không có `theme.json`, JSON sai cú pháp, thiếu `format`/`id`/`name` hoặc không có `dark`/`light`, `format` mới hơn, `id` sai quy tắc, mã màu sai, `opacity` / `imageOpacity` ngoài 0–1, ảnh sai định dạng/thiếu/hỏng, vượt giới hạn dung lượng, đường dẫn trong zip đi ra ngoài thư mục theme.

**Cảnh báo, vẫn cho nhập** (người dùng chọn *Vẫn nhập*): độ tương phản thấp, tính theo WCAG cho từng biến thể:

| Cặp | Tối thiểu |
|---|---|
| `text` trên `background` | 4.5 : 1 |
| `text` trên `surface` | 4.5 : 1 |
| `textSecondary` trên `surface` | 4.5 : 1 |
| `onPrimary` trên `primary` | 3 : 1 |
| `active` trên `surface` | 3 : 1 |
| `text` trên `surfaces.control` | 4.5 : 1 |
| `text`, `textSecondary` trên `surfaces.item` / `panel` / `bar` | 4.5 : 1 |

Với các lớp `surfaces`, app tính trên **điểm ảnh xấu nhất** (giả định sau lớp mờ là điểm trắng hoặc đen của ảnh), nên đạt ở đây là đọc được với mọi ảnh.

(`onPrimary`/`active` dùng 3:1 như chữ lớn / thành phần giao diện của WCAG; chữ trắng trên `primary` của theme Tối là 3.8:1.) Mọi theme có sẵn và theme mẫu đều đạt. Có thể tự kiểm tra trước bằng công cụ "contrast checker" bất kỳ.

Theme trùng `id` với theme đã cài: app hỏi **Thay thế** trước khi ghi đè.

## 4. Trong app

- Theme hợp lệ được **chép vào bộ nhớ riêng của app** (`files/themes/<id>/`), rút USB vẫn dùng được; nhập xong thì áp dụng luôn.
- Danh sách theme: 12 theme có sẵn + các theme đã nhập; mỗi theme có ô xem trước màu (theo chế độ Tối/Sáng đang dùng), **Áp dụng**; theme nhập có thêm **Xóa** (đang dùng thì quay về **Tối**); theme có sẵn đã bị ghi đè có **Khôi phục gốc**.
- Theme đang chọn bị hỏng/mất khi khởi động → dùng **Tối**, không crash.
- **Sao lưu** chỉ lưu theme nào đang chọn (`themeId`), không lưu file theme. Khôi phục trên máy chưa có theme đó → hiện **Tối** cho tới khi nhập theme cùng `id`.
- Không đổi theo theme: lớp phủ đen/trắng trên video (PB-20), font, cỡ chữ (chỉnh ở Cài đặt › Cỡ chữ), kích thước nút, icon, bố cục.
