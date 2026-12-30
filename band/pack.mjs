import {ru,en} from './dict16.mjs'
import fs from 'fs'
const f=o=>Object.keys(o).map(k=>{const [a,b]=o[k];if(k.length!==2||/[\t\n]/.test(a+b))throw Error(k);return k+a+'\t'+b}).join('\n')
fs.writeFileSync('src/common/ru.txt',f(ru))
fs.writeFileSync('src/common/en.txt',f(en))
