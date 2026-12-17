import {route} from '../server/core.js'
import {registry} from '../server/planner.js'
export default route(['GET'],async()=>({models:await registry()}))
