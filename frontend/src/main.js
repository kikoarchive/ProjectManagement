import {createApp} from 'vue'
import {createRouter,createWebHashHistory} from 'vue-router'
import 'bootstrap/dist/css/bootstrap.min.css'
import 'bootstrap-icons/font/bootstrap-icons.css'
import App from './App.vue'
import './style.css'
const router=createRouter({history:createWebHashHistory(),routes:[{path:'/:page?/:id?',component:{render:()=>null}}]})
createApp(App).use(router).mount('#app')
