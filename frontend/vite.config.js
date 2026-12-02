import {defineConfig} from 'vite'
import vue from '@vitejs/plugin-vue'
export default defineConfig({plugins:[vue()],server:{host:'127.0.0.1',port:Number(process.env.PM_WEB_PORT||5176),strictPort:true,proxy:{'/api':process.env.PM_API||'http://127.0.0.1:8086'}}})
