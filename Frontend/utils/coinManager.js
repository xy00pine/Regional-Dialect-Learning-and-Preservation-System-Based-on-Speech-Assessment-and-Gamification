// 方言币管理 - 查询和更新用户方言币余额
const api = require('./api.js')

function getAppInstance() {
  return getApp()
}

const coinManager = {
  // 从后端拉取最新方言币余额
  getCoin: function() {
    return new Promise((resolve, reject) => {
      const baseUrl = api.BASE_URL
      const app = getAppInstance()
      const userId = app.globalData.userId
      
      if (!userId) {
        resolve(0)
        return
      }
      
      wx.request({
        method: 'GET',
        url: baseUrl + '/user/profile',
        data: { userId },
        success: (res) => {
          if (res.statusCode === 200 && res.data && res.data.code === 200) {
            const coin = res.data.data.coin || 0
            app.globalData.coin = coin
            resolve(coin)
          } else {
            resolve(0)
          }
        },
        fail: () => {
          resolve(0)
        }
      })
    })
  },

  // 直接更新本地缓存的方言币（评测/答题后调用）
  updateCoin: function(newCoin) {
    const app = getAppInstance()
    app.globalData.coin = newCoin
  },

  // 同步读取缓存的方言币
  getCoinSync: function() {
    const app = getAppInstance()
    return app.globalData.coin || 0
  }
}

module.exports = coinManager
