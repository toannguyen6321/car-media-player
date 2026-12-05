# Claude Code session sync

Snapshot of Claude Code conversation transcripts (`sessions/*.jsonl`) and project memory (`memory/`) so work can continue on another machine (home ↔ office).

Bản hướng dẫn dạng trang web: mở [HUONG-DAN.html](HUONG-DAN.html) bằng trình duyệt.

## Trên máy khác (sau `git pull`)
```powershell
powershell -ExecutionPolicy Bypass -File .claude-session\restore-session.ps1
claude          # trong thư mục repo, rồi gõ /resume để chọn phiên cũ
```
Script tự tính thư mục `~/.claude/projects/<đường-dẫn-repo-mã-hóa>` theo vị trí clone trên máy đó, nên clone ở ổ/đường dẫn khác vẫn được.

## Trước khi commit (máy đang làm)
```powershell
powershell -ExecutionPolicy Bypass -File .claude-session\save-session.ps1
git add -A; git commit -m "Sync session"; git push
```

## Lưu ý
- Nếu không resume được phiên cũ (khác version Claude Code…), mở phiên mới: `CLAUDE.md` + `docs/08-IMPLEMENTATION-PLAN.md` đã chứa đủ quyết định để làm tiếp.
- Transcript chứa toàn bộ nội dung trao đổi (kể cả ảnh thiết kế đã đọc và email tài khoản). Nên để repo **private**.
- Không làm việc song song trên 2 máy cùng một phiên: pull/restore trước, save/push sau.
