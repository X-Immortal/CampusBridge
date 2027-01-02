export function uuid(index: number) {
  return '01950000-0000-7000-8000-' + index.toString(16).padStart(12, '0')
}
