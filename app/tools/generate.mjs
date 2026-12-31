import { createHash } from 'node:crypto'
import { execFileSync } from 'node:child_process'
import { mkdirSync, existsSync, readFileSync, writeFileSync, copyFileSync } from 'node:fs'
import { parse } from 'yaml'

const origin = process.env.CAMPUSBRIDGE_API_ORIGIN?.trim() || ''
if (origin && (new URL(origin).protocol !== 'https:' || new URL(origin).origin !== origin)) {
  throw new Error('CAMPUSBRIDGE_API_ORIGIN 请填写 HTTPS 源地址，省略路径和末尾斜杠')
}

const version = '7.28.0'
const cache = '../.cache'
mkdirSync(cache, { recursive: true })
const jar = 'openapi-generator-cli-' + version + '.jar'
const file = cache + '/' + jar
if (!existsSync(file)) {
  const url = 'https://repo.maven.apache.org/maven2/org/openapitools/openapi-generator-cli/'
  const res = await fetch(url + version + '/' + jar)
  if (!res.ok) throw new Error('下载 OpenAPI Generator 失败，HTTP ' + res.status)
  writeFileSync(file, new Uint8Array(await res.arrayBuffer()))
}
if (createHash('sha256').update(readFileSync(file)).digest('hex') !==
    '5790e99b92fb0d3c423aebe524222fbb7b835e7088bafcc4f241f93f73845b00') {
  throw new Error('OpenAPI Generator 校验失败，请清除 ' + file)
}

const tags = {
  登录与注册: 'Auth', 公开评价: 'PublicReviews', 后台用户管理: 'AdminUsers', 履约评价: 'Reviews',
  履约争议: 'Disputes', 内容发现: 'Discovery', 内容治理: 'Moderation', 任务申请: 'Applications',
  任务与履约: 'Tasks', 实名审核: 'VerificationReview', 私聊: 'Chat', 校园社区: 'Posts',
  校园实名认证: 'Verification', 用户关注: 'Follows', 用户举报: 'Reports', 用户资料: 'Profile',
  运营看板: 'Dashboard', 站内积分: 'Points', 站内通知: 'Notifications', 账号安全: 'Account'
}
const spec = parse(readFileSync('../../docs/openapi.yaml', 'utf8'))
const operations = Object.values(spec.paths).flatMap(path => Object.values(path))
for (const op of operations) {
  // 同一路径同时接受 JSON 与带图提交时，使用可选文件的 multipart 形式。
  const body = op.requestBody?.content
  if (body?.['multipart/form-data']) delete body['application/json']
  op.operationId = op.operationId.replace(/_(\d+)/g, '$1')
  op.tags = op.tags.map(tag => {
    if (!tags[tag]) throw new Error('请添加 OpenAPI 分组映射 ' + tag)
    return tags[tag]
  })
}
const input = cache + '/openapi.json'
writeFileSync(input, JSON.stringify(spec))
const output = cache + '/sdk'
execFileSync('java', ['-Dfile.encoding=UTF-8', '-Dlog.level=warn', '-jar', file, 'generate', '-g', 'typescript-axios',
  '-i', input, '-t', 'templates', '-o', output, '--type-mappings', 'set=Array,Null=null',
  '--additional-properties', 'hideGenerationTimestamp=true', '--global-property', 'apiDocs=false,modelDocs=false'
], { stdio: 'inherit' })
const target = '../entry/src/main/ets/business'
mkdirSync(target, { recursive: true })
const sdk = readFileSync(output + '/api.ts', 'utf8')
for (const op of operations) {
  if (!sdk.includes('  ' + op.operationId + '(')) throw new Error('缺少 SDK 方法 ' + op.operationId)
}
copyFileSync(output + '/api.ts', target + '/api.ts')
writeFileSync(target + '/origin.ts', 'export const configuredOrigin: string = ' + JSON.stringify(origin) + '\n')
console.log(Object.keys(spec.paths).length, '个路径，', operations.length, '个操作，',
  new Set(operations.flatMap(op => op.tags)).size, '个分组')
