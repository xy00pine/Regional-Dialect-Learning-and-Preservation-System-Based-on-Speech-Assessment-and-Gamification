const app = getApp()
const api = require('../../utils/api.js')

function handleFail(modules) {
  return () => {
    console.warn(modules + ' 数据加载失败')
  }
}

Page({
  data: {
    userId: null,
    baseUrl: api.BASE_URL,
    overview: {},
    scoreTrend: [],
    dialectProgress: [],
    calendar: [],
    improvement: {},
    radarData: {},
    weaknessData: {},
    currentPeriod: 7,
    currentMonth: '',
    weekdays: ['日', '一', '二', '三', '四', '五', '六']
  },

  onLoad(options) {
    const userId = options.userId || app.globalData.userId
    if (!userId) {
      wx.showToast({ title: '请先登录', icon: 'none' })
      return
    }
    this.setData({ userId })
    
    const now = new Date()
    const month = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
    this.setData({ currentMonth: month })
    
    this.loadAllData()
  },

  loadAllData() {
    this.loadOverview()
    this.loadScoreTrend()
    this.loadDialectProgress()
    this.loadCalendar()
    this.loadImprovement()
    this.loadRadarData()
    this.loadWeaknessAnalysis()
  },

  loadOverview() {
    wx.request({
      method: 'GET',
      url: `${this.data.baseUrl}/stats/overview`,
      data: { userId: this.data.userId },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          this.setData({ overview: res.data.data || {} })
        }
      },
      fail: handleFail('概览')
    })
  },

  loadScoreTrend() {
    wx.request({
      method: 'GET',
      url: `${this.data.baseUrl}/stats/score-trend`,
      data: { 
        userId: this.data.userId,
        days: this.data.currentPeriod
      },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          this.setData({ scoreTrend: res.data.data || [] })
        }
      },
      fail: handleFail('成绩趋势')
    })
  },

  loadDialectProgress() {
    wx.request({
      method: 'GET',
      url: `${this.data.baseUrl}/stats/dialect-progress`,
      data: { userId: this.data.userId },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          this.setData({ dialectProgress: res.data.data || [] })
        }
      },
      fail: handleFail('方言进度')
    })
  },

  loadCalendar() {
    wx.request({
      method: 'GET',
      url: `${this.data.baseUrl}/stats/calendar`,
      data: { 
        userId: this.data.userId,
        month: this.data.currentMonth
      },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          this.setData({ calendar: res.data.data || [] })
        }
      },
      fail: handleFail('学习日历')
    })
  },

  loadImprovement() {
    wx.request({
      method: 'GET',
      url: `${this.data.baseUrl}/stats/improvement`,
      data: { userId: this.data.userId },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          this.setData({ improvement: res.data.data || {} })
        }
      },
      fail: handleFail('进步分析')
    })
  },

  loadRadarData() {
    wx.request({
      method: 'GET',
      url: `${this.data.baseUrl}/stats/radar`,
      data: { userId: this.data.userId },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          this.setData({ radarData: res.data.data || {} })
        }
      },
      fail: handleFail('能力雷达')
    })
  },

  loadWeaknessAnalysis() {
    wx.request({
      method: 'GET',
      url: `${this.data.baseUrl}/stats/weakness`,
      data: { userId: this.data.userId },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          this.setData({ weaknessData: res.data.data || {} })
        }
      },
      fail: handleFail('薄弱分析')
    })
  },

  changePeriod(e) {
    const days = parseInt(e.currentTarget.dataset.days)
    this.setData({ currentPeriod: days })
    this.loadScoreTrend()
  },

  onPullDownRefresh() {
    this.loadAllData()
    wx.stopPullDownRefresh()
  }
})
