const { initUser } = require('./utils/api.js')
const { config, currentEnv } = require('./config/env.js')

App({
  globalData: {
    userId: null,
    coin: 0,
    currentDialect: 'henan',
    env: currentEnv,
    baseUrl: config.baseUrl,
    materialUrl: config.materialUrl
  },

  onLaunch() {
    console.log('========================================')
    console.log('小程序启动')
    console.log('当前环境:', config.name)
    console.log('API地址:', config.baseUrl)
    console.log('素材地址:', config.materialUrl)
    console.log('========================================')
    
    const savedUserId = wx.getStorageSync('userId')
    if (savedUserId) {
      console.log('使用已保存的userId:', savedUserId)
      this.globalData.userId = savedUserId
      const savedCoin = wx.getStorageSync('coin')
      if (savedCoin) {
        this.globalData.coin = savedCoin
      }
      return
    }
    
    this.initUser()
  },

  initUser() {
    initUser()
      .then((res) => {
        if (res && res.code === 200 && res.data) {
          const d = res.data
          this.globalData.userId = d.userId
          this.globalData.coin = d.coin || 0
          wx.setStorageSync('userId', d.userId)
          wx.setStorageSync('coin', d.coin || 0)
          console.log('用户初始化成功, userId:', d.userId)
        }
      })
      .catch((e) => console.warn('initUser fail', e))
  }
})
