# Hướng dẫn tạo và sửa theme

Theme đổi **màu** và **ảnh nền** của Car Media Player mà không cần cài lại app. Một theme là một file **.zip** gồm `theme.json` (các mã màu) và ảnh (nếu có). App không có công cụ tạo theme: bạn sửa file bằng công cụ bất kỳ trên máy tính, nén lại thành `.zip`, chép sang đầu xe và nhập vào app.

> Bản HTML dễ đọc hơn (có ô màu xem trước): [huong-dan.html](huong-dan.html). Quy định đầy đủ của định dạng: [docs/10-THEME-FORMAT.md](../10-THEME-FORMAT.md).

## Trong thư mục này

| File / thư mục | Là gì | Dùng khi |
|---|---|---|
| `theme-mau.zip` | Theme mẫu "Đại dương": đủ mọi khoá, có bản Tối và Sáng, có ảnh Home và ảnh nền. | Nhập thử, hoặc xem một theme có ảnh trông thế nào. |
| `theme-mau/` | Nội dung đã giải nén của `theme-mau.zip`. | Làm **theme mới** có ảnh. |
| `co-san/<id>.zip` | 12 theme có sẵn trong app, dạng file (10 theme có ảnh kèm ảnh). | Nhập để xem, hoặc làm gốc để sửa. |
| `co-san/<id>/theme.json` | `theme.json` của từng theme có sẵn (Tối/Sáng ghi đủ mọi màu và ô Home). | **Sửa một theme có sẵn**, hoặc làm theme mới từ màu của nó. |

12 theme có sẵn và `id` của chúng (10 theme có ảnh lấy từ `design_UI/themes/v2`, nằm sẵn trong APK):

| Theme | `id` | Biến thể |
|---|---|---|
| Tối (mặc định) | `dark` | chỉ Tối |
| Sáng | `light` | chỉ Sáng |
| Bình minh – Solar Energy | `sunrise` | Tối + Sáng, có ảnh |
| Hoàng hôn – Radiant Horizon | `sunset` | Tối + Sáng, có ảnh |
| Mùa xuân – Sakura Pink | `spring` | Tối + Sáng, có ảnh |
| Mùa hè – Summer Fiesta | `summer` | Tối + Sáng, có ảnh |
| Mùa thu – Ruby Autumn | `autumn` | Tối + Sáng, có ảnh |
| Mùa đông – Ice Crystal | `winter` | Tối + Sáng, có ảnh |
| Tết Việt | `vietnamese-tet` | Tối + Sáng, có ảnh |
| Tranh Đông Hồ | `dong-ho` | Tối + Sáng, có ảnh |
| Diamond Cave | `diamond-cave` | Tối + Sáng, có ảnh |
| KP Demon Hunters | `kp-demon-hunters` | Tối + Sáng, có ảnh |

## Cần gì

- Một trình soạn văn bản: Notepad cũng được, nhưng nên dùng **VS Code** hoặc **Notepad++** vì chúng báo lỗi cú pháp JSON và (VS Code) hiện ô màu cạnh mã `#RRGGBB`.
- Một công cụ chọn màu: color picker trong VS Code, trên web, hoặc trong phần mềm ảnh.
- Phần mềm ảnh (nếu muốn có ảnh): bất kỳ, xuất ra **JPG**, **PNG** hoặc **WebP**.
- Công cụ nén zip: có sẵn trong Windows.

## Cách 1 — Sửa một theme có sẵn (ghi đè)

Ví dụ: đổi màu chính của **Mùa thu** sang xanh lá.

1. Chép thư mục `co-san/autumn/` ra chỗ khác, ví dụ `Desktop\autumn\`.
2. Mở `theme.json`, **giữ nguyên** `"id": "autumn"`.
3. Sửa màu muốn đổi, ví dụ trong `"dark"` › `"colors"`:
   ```json
   "primary": "#2E7D32",
   ```
   Muốn đổi cả bản Sáng thì sửa thêm trong `"light"` › `"colors"`.
4. (Nên làm) đổi `"name_vi"` và `"version"`, ví dụ `"name_vi": "Thu xanh"`, `"version": "1.1"`. App hiện tên và phiên bản này để bạn biết theme đang dùng bản sửa nào.
5. Nén thành `.zip` (xem [Nén file zip](#nén-file-zip)) và [nhập vào app](#nhập-vào-app).
6. App hỏi *"File này dùng id của theme có sẵn 'Mùa thu'…"* → bấm **Thay thế**.

Kết quả: dòng **Mùa thu** trong danh sách dùng màu của bạn, ghi *"Đã thay bằng 'Thu xanh' v1.1"*. Không có dòng mới nào được thêm.

- **Quay về màu gốc:** bấm nút **Khôi phục gốc** (biểu tượng đồng hồ quay ngược) trên dòng đó. Theme vẫn được chọn, chỉ bỏ bản sửa.
- **Sửa tiếp:** sửa file, tăng `version`, nhập lại. Bản mới thay bản trước.

## Cách 2 — Làm theme mới

1. Chép thư mục làm gốc:
   - `theme-mau/` nếu muốn có ảnh;
   - hoặc `co-san/<id>/` nếu thích màu của một theme có sẵn.
2. Mở `theme.json` và đổi **`id`** sang tên mới, chỉ dùng chữ thường không dấu, số và dấu `-`, dài 3–40 ký tự. Ví dụ `"id": "hong-pastel"`.
   **Quan trọng:** nếu giữ `id` của theme có sẵn thì bạn đang *ghi đè* theme đó (Cách 1), không tạo theme mới.
3. Đổi `name` (tên tiếng Anh), `name_vi` (tên tiếng Việt), `author`, `version`.
4. Sửa màu (xem [Các màu và chỗ dùng](#các-màu-và-chỗ-dùng)) và ảnh (xem [Ảnh](#ảnh)).
5. Nén thành `.zip` và nhập vào app.

Theme mới xuất hiện ở cuối danh sách, có nút **Xóa**.

Không cần ghi đủ mọi khoá. Thiếu màu nào thì app lấy màu của theme **Tối** (cho bản `dark`) hoặc **Sáng** (cho bản `light`). Theme nhỏ nhất chỉ cần:

```json
{ "format": 2, "id": "vang", "name": "Gold", "dark": { "colors": { "primary": "#E0B030", "onPrimary": "#1A1A1A" } } }
```

## Cấu trúc `theme.json`

```json
{
  "format": 2,                 // luôn là 2
  "id": "hong-pastel",          // định danh, xem trên
  "name": "Pastel Pink",        // tên (tiếng Anh)
  "name_vi": "Hồng pastel",     // tên khi app ở tiếng Việt (không bắt buộc)
  "author": "Tên bạn",          // không bắt buộc
  "version": "1.0",             // không bắt buộc
  "dark":  { … },               // bản Tối
  "light": { … }                // bản Sáng
}
```

> JSON **không cho phép chú thích** `//`. Các chú thích ở trên chỉ để giải thích, đừng chép chúng vào file.

Mỗi bản (`dark`, `light`) có 6 phần, phần nào cũng không bắt buộc:

```json
"dark": {
  "background":   { "color": "#0A1420", "image": "background.jpg", "imageOpacity": 1.0 },
  "surfaces":     { "item": { "color": "#12202F", "opacity": 0.80 }, … },
  "colors":       { "primary": "#1C8FB5", … },
  "homeTiles":    { "allMedia": ["#1C8FB5", "#0E5470"], … },
  "heroGradient": ["#0A2A4A", "#0E5470", "#1FA39A"],
  "images":       { "hero": "hero.jpg" }
}
```

- **Có cả `dark` và `light`:** dòng *Cài đặt › Hiển thị › Chế độ Tối / Sáng* chọn bản. Với *Tự động*, app tối vào ban đêm.
- **Chỉ có một bản:** app dùng bản đó ở mọi chế độ.

### Mã màu

Viết `"#RRGGBB"`, ví dụ `"#397FF0"`. Muốn màu trong suốt thì thêm độ mờ phía trước: `"#AARRGGBB"`, ví dụ `"#80000000"` là đen mờ 50%. Không phân biệt chữ hoa, chữ thường.

## Nền và các lớp

```json
"background": { "color": "#1A2025", "image": "background.webp", "imageOpacity": 1.0 },
"surfaces": {
  "item":    { "color": "#252D32", "opacity": 0.80 },
  "panel":   { "color": "#252D32", "opacity": 0.85 },
  "bar":     { "color": "#252D32", "opacity": 0.88 },
  "control": { "color": "#343B43", "opacity": 0.90 }
}
```

| Khoá trong `background` | Ý nghĩa | Khi bỏ trống |
|---|---|---|
| `color` | Màu nền màn hình và thanh hệ thống | Màu nền của theme Tối/Sáng |
| `gradient` | 2–5 màu, từ trên xuống dưới, vẽ trên `color` | Không có |
| `image` | Ảnh nền màn **Danh sách** và các màn **Quản lý**, cắt cho vừa màn hình, nên dùng 1920×1080. **Không** dùng ở màn Phát, Lái xe, màn hình chờ. | Không có |
| `imageOpacity` | Độ rõ của ảnh, `0`–`1`. `1` = ảnh hiện nguyên, nhỏ hơn thì màu nền lộ ra | `1` |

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

**Theme dùng ảnh:** để `imageOpacity` là `1`, chỉnh `item.opacity` trong khoảng `0.75`–`0.85`. Ảnh hiện rõ ở khoảng trống giữa các item, chữ vẫn dễ đọc.
**Theme dùng màu:** để `item.opacity` là `0`, các lớp khác là `1`. Muốn từng bài nổi thành thẻ thì tăng `item.opacity`.

## Các màu và chỗ dùng

| Khoá | Chỗ dùng | Gợi ý |
|---|---|---|
| `background` | Như `background.color`; chỉ dùng khi không có phần `background` | Bản Tối: rất tối. Bản Sáng: rất sáng. |
| `surface` | Thẻ, khung, bảng (Cài đặt, danh sách) | Lệch nhẹ so với `background`. |
| `surfaceHigh` | Nút thường, menu, hộp thoại | Lệch thêm một bậc nữa. |
| `border` | Viền, đường kẻ, rãnh thanh tua | |
| `primary` | Nút chính, tab/mục đang chọn, thanh tua đã phát | Màu nhận diện của theme. |
| `onPrimary` | Chữ và icon trên nền `primary` | Để `#FFFFFF`; đổi sang màu tối nếu `primary` là màu sáng (vàng, cam nhạt). |
| `active` | Bài đang phát, mục đang chọn trong menu, ô tìm kiếm | Nổi rõ trên `surface`. |
| `text` | Chữ chính, icon | |
| `textSecondary` | Chữ phụ: thời lượng, mô tả | Nhạt hơn `text` nhưng vẫn phải dễ đọc. |
| `favorite` | Tim yêu thích | |
| `success` | Thông báo thành công | |
| `warning` | Cảnh báo | |
| `error` | Nút xóa, lỗi | |
| `folder` | Icon thư mục | |
| `videoFile` | Nhãn MP4, MKV… trong Quản lý tệp | |

**6 ô màn Home** (`homeTiles`): `allMedia` (Tất cả Media), `video`, `audio` (Âm thanh), `favorites` (Yêu thích), `playlists`, `stats` (Thống kê). Mỗi ô là `["#màu-trái", "#màu-phải"]` (gradient) hoặc `["#màu"]` (một màu). Chữ trên ô luôn trắng, nên chọn màu đủ đậm.

**`heroGradient`:** nền khung lớn đầu màn Home khi không có ảnh `hero`. Gồm 2–5 màu, xếp từ trên xuống dưới.

## Ảnh

| Khoá | Chỗ dùng | Kích thước nên dùng |
|---|---|---|
| `hero` | Khung lớn đầu màn Home, thay cho gradient | Ảnh ngang ≈ 1600×500. Khung hiển thị rất dẹt (≈1550×160 trên màn 1920×1080), nên đặt phần quan trọng ở **dải giữa**. |

Ảnh nền đặt ở `background.image` (xem [Nền và các lớp](#nền-và-các-lớp)).

- Ảnh để cạnh `theme.json` (hoặc trong thư mục con, ví dụ `"img/nen.jpg"`).
- Định dạng JPG, PNG hoặc WebP; mỗi ảnh ≤ 4 MB; cả zip ≤ 10 MB.
- Ảnh rộng hơn 1920 px được app tự thu nhỏ.
- Ảnh nền rối làm mắt khó tập trung khi lái xe: nên dùng ảnh **ít chi tiết**, và bản Tối dùng ảnh tối.
- Bản Sáng có thể không dùng ảnh nền: bỏ khoá `image` trong `"light"` › `"background"` (như theme mẫu).

## Độ tương phản (đọc được dưới nắng)

Khi nhập, app kiểm tra các cặp màu sau. Nếu thấp hơn mức tối thiểu, app **chỉ cảnh báo** và vẫn cho nhập (bấm *Vẫn nhập*):

| Cặp màu | Tối thiểu |
|---|---|
| `text` trên `background` | 4.5 : 1 |
| `text` trên `surface` | 4.5 : 1 |
| `textSecondary` trên `surface` | 4.5 : 1 |
| `onPrimary` trên `primary` | 3 : 1 |
| `active` trên `surface` | 3 : 1 |
| `text` trên `surfaces.control` | 4.5 : 1 |
| `text`, `textSecondary` trên `surfaces.item` / `panel` / `bar` | 4.5 : 1 |

Với `surfaces`, app tính theo điểm ảnh xấu nhất (trắng hoặc đen) sau lớp mờ. Bị cảnh báo thì tăng `opacity` của lớp đó, hoặc cho `textSecondary` gần với `text` hơn.

Có thể tự kiểm tra trước bằng một trang "contrast checker" bất kỳ trên mạng: nhập 2 mã màu, xem tỷ lệ.

## Nén file zip

Trên Windows:

1. Mở thư mục theme, chọn `theme.json` và các ảnh.
2. Chuột phải › **Send to › Compressed (zipped) folder** (Windows 11: **Compress to ZIP file**).
3. Đổi tên file zip nếu muốn, ví dụ `hong-pastel.zip`. Đuôi phải là **`.zip`**.

Nén cả thư mục (zip chứa `ten-thu-muc/theme.json`) cũng được. File khác trong zip (ghi chú, file thiết kế) sẽ bị bỏ qua.

## Nhập vào app

1. Chép file `.zip` sang đầu xe: USB, thẻ nhớ hoặc bộ nhớ trong.
2. Trong app: **Cài đặt › Hiển thị › Theme › Nhập theme…** rồi chọn file. Trình chọn file chỉ cho chọn file `.zip`.
3. Theme hợp lệ được chép vào app và **áp dụng ngay**. Rút USB ra theme vẫn còn.
4. App hỏi trước khi nhập nếu:
   - file dùng `id` của theme có sẵn → **Thay thế** để ghi đè theme đó;
   - file trùng `id` với theme đã nhập trước → **Thay thế** để cập nhật;
   - có cặp màu tương phản thấp → **Vẫn nhập**, hoặc **Hủy** rồi sửa lại.

Sao lưu chỉ lưu *theme nào đang chọn*, không lưu file theme. Khi khôi phục sang máy khác, hãy nhập lại file theme.

## Lỗi thường gặp

| App báo | Cách sửa |
|---|---|
| File theme phải là file .zip | Đổi đuôi hoặc nén lại đúng `.zip` (không dùng `.rar`, `.7z`). |
| Không tìm thấy theme.json… | `theme.json` phải ở gốc zip, hoặc trong đúng một thư mục. Kiểm tra lại tên file (không phải `theme.json.txt`). Trong Windows Explorer, bật *View › File name extensions* để thấy đuôi file. |
| theme.json không đúng cú pháp JSON | Thường do thiếu/thừa dấu phẩy, thiếu ngoặc kép, hoặc có chú thích `//`. Mở bằng VS Code để thấy dòng lỗi. |
| theme.json thiếu mục bắt buộc | Cần có `format`, `id`, `name` và ít nhất một trong `dark` / `light`. |
| id không hợp lệ | Chỉ dùng chữ thường không dấu, số, dấu `-`, dài 3–40 ký tự. Không dùng `default`. |
| Mã màu sai | Đúng dạng `"#RRGGBB"` hoặc `"#AARRGGBB"`, có dấu `#` và ngoặc kép. Ô Home: 1–2 màu; `heroGradient`: 2–5 màu. |
| Ảnh lỗi hoặc thiếu | Tên ảnh trong `images` / `background` phải trùng **chính xác** tên file trong zip, kể cả hoa/thường (`Hero.JPG` ≠ `hero.jpg`). Ảnh phải là PNG / JPG / WebP. |
| File theme quá lớn | Zip ≤ 10 MB, mỗi ảnh ≤ 4 MB. Giảm chất lượng JPG hoặc kích thước ảnh. |
| Theme dùng định dạng mới hơn | `format` phải là `2`, hoặc cập nhật app (app 1.0.11 trở về trước chỉ nhận `1`). |
| Đường dẫn trong zip không hợp lệ | Không dùng `..`, `C:` hay đường dẫn tuyệt đối trong tên ảnh. |

## Mẹo

- Mỗi lần sửa chỉ đổi vài màu rồi nhập thử, sẽ dễ thấy màu nào nằm ở đâu.
- Kiểm tra cả hai bản: chuyển *Chế độ Tối / Sáng* trong Cài đặt.
- Ô xem trước trong danh sách theme: nền ô là `background`, 5 chấm là `surface`, `primary`, `active`, `text`, `favorite`.
- Trên xe nên ưu tiên chữ dễ đọc hơn đẹp: nền tối, chữ sáng, tương phản cao.
- Giữ lại file theme gốc (chưa nén) trên máy tính để lần sau sửa tiếp.
