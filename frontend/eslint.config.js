import js from '@eslint/js'
import vue from 'eslint-plugin-vue'
import globals from 'globals'

export default [
  {
    ignores: ['dist/**', 'node_modules/**']
  },
  js.configs.recommended,
  {
    files: ['verification/**/*.mjs'],
    languageOptions: { globals: globals.node }
  },
  ...vue.configs['flat/recommended'],
  {
    files: ['**/*.js', '**/*.vue'],
    languageOptions: {
      globals: globals.browser
    },
    rules: {
      'vue/multi-word-component-names': 'off'
    }
  }
]
