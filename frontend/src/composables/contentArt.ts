import bike from '@/assets/illustrations/bike.svg'
import books from '@/assets/illustrations/books.svg'
import camera from '@/assets/illustrations/camera.svg'
import chat from '@/assets/illustrations/chat.svg'
import clock from '@/assets/illustrations/clock.svg'
import lab from '@/assets/illustrations/lab.svg'
import mic from '@/assets/illustrations/mic.svg'
import swap from '@/assets/illustrations/swap.svg'
import telescope from '@/assets/illustrations/telescope.svg'
import tools from '@/assets/illustrations/tools.svg'
import type { Schema } from '@/api/types'

/*
 * 发现页的配图按话题与标题匹配；接口还没有封面字段，所以用一组固定插画承担视觉节奏。
 * 匹配不到时按条目 id 取模，保证同一条内容每次落到同一张图。
 */
const pool = [bike, books, camera, chat, clock, lab, mic, swap, telescope, tools]

const rules: [RegExp, string][] = [
  [/骑行|单车|自行车|车筐|链条|变速/, bike],
  [/维修|键盘|工具|修理|内六角|螺丝|插座|电路|设备/, tools],
  [/摄影|拍照|相机|镜头|反光板|定妆|月亮|星空|天文|观测/, telescope],
  [/书|教材|词典|字典|阅读|笔记|装订|旧书|海报|印刷/, books],
  [/访谈|朗读|播客|录音|讲座|话筒|试读|问卷/, mic],
  [/跑腿|代办|送达|快递|取件|带来|送到|接单|跑/, clock],
  [/闲置|转让|交换|二手|换|借|出/, swap],
  [/实验|课程|辅导|作业|学习|自习|复习|考试|建模/, lab],
  [/求助|讨论|问|怎么|有没有|招募|组队|搭子/, chat]
]

export function contentArt(item: Schema<'ContentItemView'>) {
  const text = [item.title, ...(item.tags ?? []), item.summary].filter(Boolean).join(' ')
  for (const [pattern, art] of rules) {
    if (pattern.test(text)) return art
  }
  const seed = (item.sourceId ?? 0) + (item.itemType === 'TASK' ? 3 : 0)
  return pool[Math.abs(seed) % pool.length]
}
