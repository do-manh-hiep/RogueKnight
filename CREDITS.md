# Credits

## Bootstrap assets

Các tài nguyên dưới đây được đối chiếu bằng SHA-256 với repository
gdx-liftoff. Đây là tài nguyên mẫu dùng trong development, chưa phải
hình ảnh hoặc nhận diện chính thức của RogueKnight.

| Files | Source | Attribution / license |
| --- | --- | --- |
| `assets/libgdx.png` | gdx-liftoff: `src/main/resources/generator/templates/libgdx.png` | libGDX logo; giấy phép upstream gdx-liftoff: Apache-2.0 |
| `lwjgl3/icons/logo.png`, `logo.ico`, `logo.icns` | gdx-liftoff: `src/main/resources/icons/` | Icon mẫu từ gdx-liftoff; Space Shuttle của Delapouite, CC BY 3.0; sử dụng các bản upstream, không sửa thêm trong RogueKnight |

Sources:

- [https://github.com/libgdx/gdx-liftoff](https://github.com/libgdx/gdx-liftoff)
- [https://game-icons.net/1x1/delapouite/space-shuttle.html](https://game-icons.net/1x1/delapouite/space-shuttle.html)
- [https://creativecommons.org/licenses/by/3.0/](https://creativecommons.org/licenses/by/3.0/)

License copies:

- `licenses/gdx_liftoff_apache_2.0.txt`
- `licenses/space_shuttle_cc_by_3.0.txt`

Các giấy phép trên áp dụng cho nội dung bên ngoài tương ứng,
không cấp giấy phép nguồn mở cho code do nhóm RogueKnight viết.

## Window icons

Bốn icon được `Lwjgl3Launcher` dùng qua `setWindowIcon(...)`.
SHA-256 khớp các file upstream tại revision được liên kết dưới đây.
Upstream không nêu tên tác giả cá nhân cho từng file.

| File | Creator / attribution | Source URL | License / usage |
| --- | --- | --- | --- |
| `lwjgl3/src/main/resources/libgdx16.png` | libGDX contributors; icon được cung cấp qua gdx-liftoff | [src/main/resources/icons/libgdx16.png](https://github.com/libgdx/gdx-liftoff/blob/db77d7a163f143d93e9d100fdc6946b1ee6fecc3/src/main/resources/icons/libgdx16.png) | Apache-2.0 theo upstream gdx-liftoff; xem [libGDX Brand Guidelines](https://libgdx.com/brand/) |
| `lwjgl3/src/main/resources/libgdx32.png` | libGDX contributors; icon được cung cấp qua gdx-liftoff | [src/main/resources/icons/libgdx32.png](https://github.com/libgdx/gdx-liftoff/blob/db77d7a163f143d93e9d100fdc6946b1ee6fecc3/src/main/resources/icons/libgdx32.png) | Apache-2.0 theo upstream gdx-liftoff; xem [libGDX Brand Guidelines](https://libgdx.com/brand/) |
| `lwjgl3/src/main/resources/libgdx64.png` | libGDX contributors; icon được cung cấp qua gdx-liftoff | [src/main/resources/icons/libgdx64.png](https://github.com/libgdx/gdx-liftoff/blob/db77d7a163f143d93e9d100fdc6946b1ee6fecc3/src/main/resources/icons/libgdx64.png) | Apache-2.0 theo upstream gdx-liftoff; xem [libGDX Brand Guidelines](https://libgdx.com/brand/) |
| `lwjgl3/src/main/resources/libgdx128.png` | libGDX contributors; icon được cung cấp qua gdx-liftoff | [src/main/resources/icons/libgdx128.png](https://github.com/libgdx/gdx-liftoff/blob/db77d7a163f143d93e9d100fdc6946b1ee6fecc3/src/main/resources/icons/libgdx128.png) | Apache-2.0 theo upstream gdx-liftoff; xem [libGDX Brand Guidelines](https://libgdx.com/brand/) |

Không chỉnh sửa thêm các icon trong RogueKnight. Đây là icon mẫu development, cần thay bằng nhận diện riêng trước khi phát hành.

## RogueKnight UI and piece art

Do nhóm RogueKnight tự vẽ bằng code, không lấy từ nguồn ngoài:
`tools/art/generate_ui_assets.py` sinh toàn bộ `assets/images/ui/**` (nền menu, logo, khung, nút,
icon, marker, hiệu ứng, ô bàn cờ, tảng đá) và `assets/images/pieces/v2/*.png` (6 quân cờ).
Muốn sửa hình thì sửa script rồi chạy lại `python tools/art/generate_ui_assets.py`, không sửa PNG.

## Fonts

| File | Source | License |
| --- | --- | --- |
| `assets/fonts/PixelifySans.ttf` | [Google Fonts: Pixelify Sans](https://github.com/google/fonts/tree/main/ofl/pixelifysans) | SIL OFL 1.1, `licenses/pixelify_sans_ofl_1.1.txt` |
| `assets/fonts/VT323-Regular.ttf` | [Google Fonts: VT323](https://github.com/google/fonts/tree/main/ofl/vt323) | SIL OFL 1.1, `licenses/vt323_ofl_1.1.txt` |

`assets/fonts/BeVietnamPro-Regular.ttf` và các ảnh cũ trong `assets/images/{board,pieces,rocks}`
đến từ nhánh tích hợp T-05 và hiện không còn được game dùng; người thêm cần bổ sung nguồn/license
hoặc xoá chúng.

## Adding assets

Khi thêm tài nguyên bên ngoài, ghi file, tác giả, URL nguồn, license
và các chỉnh sửa đã thực hiện. Lưu bản giấy phép hoặc thông báo
đi kèm khi giấy phép yêu cầu. Không suy ra license chỉ từ tên file
hoặc từ việc tài nguyên được tải miễn phí.
