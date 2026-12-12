import { create } from 'tar'
import { build } from 'esbuild'
import { cpSync, statSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs'

// ohpm 不接受 npm registry。分别打包四个 ESM 入口，让客户端和传输层共用同一份 RxJS。
const entries = {
  '@ag-ui/core': 'export * from "@ag-ui/core"',
  rxjs: 'export * from "rxjs"',
  'eventsource-parser': 'export * from "eventsource-parser"',
  '@ag-ui/client': 'export * from "@ag-ui/client"'
}
for (const [name, contents] of Object.entries(entries)) {
  const pkg = JSON.parse(readFileSync('node_modules/' + name + '/package.json', 'utf8'))
  const dir = 'vendor/' + name.split('/').at(-1)
  mkdirSync(dir, { recursive: true })
  const client = name === '@ag-ui/client'
  await build({
    stdin: { contents, resolveDir: process.cwd() }, bundle: true,
    format: 'esm', platform: 'browser', target: 'es2020', outfile: dir + '/index.js',
    legalComments: 'inline',
    plugins: client ? [{
      name: 'shared-modules',
      setup(ctx) {
        ctx.onResolve({ filter: /^rxjs(\/operators)?$/ }, () => ({ path: 'rxjs', external: true }))
        ctx.onResolve({ filter: /^@ag-ui\/core$/ }, () => ({ path: '@ag-ui/core', external: true }))
      }
    }] : []
  })
  const types = 'node_modules/' + name + (name === 'rxjs' ? '/dist/types' : '/dist')
  cpSync(types, dir, { recursive: true, filter: path => statSync(path).isDirectory() || path.endsWith('.d.ts') })
  writeFileSync(dir + '/oh-package.json5', JSON.stringify({
    name, version: pkg.version, artifactType: 'original', license: pkg.license, main: 'index.js', types: 'index.d.ts',
    dependencies: client ? { rxjs: pkg.dependencies.rxjs, '@ag-ui/core': pkg.dependencies['@ag-ui/core'] } : {}
  }, null, 2))
  await create({
    cwd: dir, file: dir + '.har', prefix: 'package', portable: true, noMtime: true,
    gzip: true, filter: path => !path.includes('oh_modules')
  }, ['.'])
}
