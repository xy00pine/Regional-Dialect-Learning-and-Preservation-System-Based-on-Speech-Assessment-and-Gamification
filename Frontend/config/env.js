const ENV = {
  dev: {
    name: '本地开发环境',
    baseUrl: 'http://localhost:8081/api',
    materialUrl: 'http://localhost:8082',
    cosUrl: 'https://sucai-1300044020.cos.ap-beijing.myqcloud.com',
    tencentMapKey: 'IHXBZ-VRXCH-EKQD7-WLR4U-U52XS-7KBAO',
    description: '用于本地开发调试'
  },
  prod: {
    name: '虚拟机生产环境',
    baseUrl: 'http://192.168.38.38:8081/api',
    materialUrl: 'http://192.168.38.38:8082',
    cosUrl: 'https://sucai-1300044020.cos.ap-beijing.myqcloud.com',
    tencentMapKey: 'IHXBZ-VRXCH-EKQD7-WLR4U-U52XS-7KBAO',
    description: '用于生产部署'
  }
}

function detectEnvironment() {
  const accountInfo = wx.getAccountInfoSync ? wx.getAccountInfoSync() : null
  if (accountInfo && accountInfo.miniProgram) {
    const envVersion = accountInfo.miniProgram.envVersion
    if (envVersion === 'release') {
      return 'prod'
    }
  }
  
  const currentEnv = 'prod'
  
  if (currentEnv === 'prod') {
    console.log('⚠️ 当前为生产环境配置，但运行在开发工具中')
    console.log('如需切换到本地开发环境，请修改 env.js 中的 currentEnv 为 "dev"')
  }
  
  return currentEnv
}

const currentEnv = detectEnvironment()
const config = ENV[currentEnv]

console.log('========================================')
console.log('环境配置信息:')
console.log(`  环境: ${config.name}`)
console.log(`  API: ${config.baseUrl}`)
console.log(`  素材: ${config.materialUrl}`)
console.log(`  说明: ${config.description}`)
console.log('========================================')

module.exports = {
  ENV,
  currentEnv,
  config,
  baseUrl: config.baseUrl,
  materialUrl: config.materialUrl,
  cosUrl: config.cosUrl,
  tencentMapKey: config.tencentMapKey
}
