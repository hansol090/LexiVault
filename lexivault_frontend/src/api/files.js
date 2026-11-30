// 이미지 업로드 API
import { request } from './client'

// 이미지 한 장 업로드 → { url, originalName, size } (url을 본문에 ![이름](url)로 넣음)
export function uploadImage(file) {
  // 파일은 JSON이 아니라 multipart/form-data로 보냄 (필드 이름 file)
  const form = new FormData()
  form.append('file', file)
  return request('/files', { method: 'POST', body: form })
}
