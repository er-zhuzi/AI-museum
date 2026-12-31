// 游客端用到的 Vant 组件和样式
import { Button, Cell, CellGroup, Checkbox, Dialog, Empty, Field, Icon, NavBar, Popup, Radio, RadioGroup, Search, Tabbar, TabbarItem } from 'vant'
import 'vant/lib/index.css'
import './visitor.css'

const components = [Button, Cell, CellGroup, Checkbox, Dialog, Empty, Field, Icon, NavBar, Popup, Radio, RadioGroup, Search, Tabbar, TabbarItem]

export default {
  install: app => components.forEach(component => app.use(component)),
}
