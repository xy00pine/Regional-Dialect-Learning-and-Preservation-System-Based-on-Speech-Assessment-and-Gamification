const { initUser, getSentenceList, getRegionProgress } = require('../../utils/api.js')

const DIALECT_OPTIONS = [
  { value: 'henan', name: '河南话' },
  { value: 'sichuan', name: '四川话' },
  { value: 'wuyu', name: '吴语' },
  { value: 'yueyu', name: '粤语' }
]

Page({
  data: {
    userId: null,
    coin: 0,
    fireCount: 0,
    currentDialect: 'henan',
    dialectIndex: 0,
    dialectNames: DIALECT_OPTIONS.map((d) => d.name),
    dialectValues: DIALECT_OPTIONS.map((d) => d.value),
    levels: [],
    loading: false,
    regionProgress: [],
    mapHeight: 400,
    difficultyFilter: 0,
    difficultyOptions: [
      { value: 0, label: '全部' },
      { value: 1, label: '入门' },
      { value: 2, label: '初级' },
      { value: 3, label: '中级' },
      { value: 4, label: '高级' },
      { value: 5, label: '精通' }
    ]
  },

  onLoad() {
    const systemInfo = wx.getWindowInfo()
    const screenHeight = systemInfo.windowHeight
    const mapHeight = Math.floor(screenHeight * 0.45)
    this.setData({ mapHeight })
    
    const app = getApp()
    const saved = app.globalData.currentDialect
    let index = 0
    if (saved) {
      const i = DIALECT_OPTIONS.findIndex((d) => d.value === saved)
      if (i >= 0) index = i
    }
    this.setData({ dialectIndex: index, currentDialect: DIALECT_OPTIONS[index].value })
    this.ensureUser()
  },

  ensureUser() {
    const app = getApp()
    if (app.globalData.userId) {
      this.setData({
        userId: app.globalData.userId,
        coin: app.globalData.coin || 0
      })
      this.loadLevels()
      this.loadFireCount()
      return
    }
    
    initUser()
      .then(res => {
        if (res && res.code === 200) {
          const data = res.data || {}
          app.globalData.userId = data.userId
          app.globalData.coin = data.coin
          this.setData({
            userId: data.userId,
            coin: data.coin
          })
          this.loadLevels()
          this.loadFireCount()
        } else {
          wx.showToast({ title: '用户初始化失败', icon: 'none' })
        }
      })
      .catch(() => {
        wx.showToast({ title: '网络错误', icon: 'none' })
      })
  },

  loadLevels() {
    this.setData({ loading: true })
    
    const difficulty = this.data.difficultyFilter > 0 ? this.data.difficultyFilter : null
    getSentenceList(this.data.userId, this.data.currentDialect, null, difficulty)
      .then(res => {
        if (res && res.code === 200) {
          const list = res.data || []
          const processedList = list.map((item, index) => {
            return {
              ...item,
              id: item.id,
              title: item.sentenceTitle,
              dialectText: item.sentenceTitle,
              _nodeState: item.learned ? 'completed' : (index === 0 ? 'current' : 'unlocked'),
              unlocked: true,
              passed: item.learned === 1
            }
          })
          this.setData({ levels: processedList })
        } else {
          wx.showToast({ title: '加载例句失败', icon: 'none' })
        }
      })
      .catch(() => {
        wx.showToast({ title: '网络错误', icon: 'none' })
      })
      .finally(() => {
        this.setData({ loading: false })
      })
    
    this.loadRegionProgress()
  },

  _computeNodeStates(list) {
    let currentAssigned = false
    return list.map((item) => {
      let state = 'locked'
      if (item.unlocked) {
        if (item.passed) state = 'completed'
        else if (!currentAssigned) {
          state = 'current'
          currentAssigned = true
        } else state = 'unlocked'
      }
      return { ...item, _nodeState: state }
    })
  },

  onTapLevel(e) {
    const level = e.currentTarget.dataset.level
    if (!level.unlocked) {
      wx.showToast({ title: '该关卡暂未解锁', icon: 'none' })
      return
    }
    this._navigateToPractice(level)
  },

  onStartHere(e) {
    const level = e.currentTarget.dataset.level
    this._navigateToPractice(level)
  },

  onDialectChange(e) {
    const index = parseInt(e.detail.value, 10)
    const value = DIALECT_OPTIONS[index].value
    const app = getApp()
    app.globalData.currentDialect = value
    this.setData({
      dialectIndex: index,
      currentDialect: value
    })
    this.loadLevels()
    this.loadRegionProgress()
  },

  onDifficultyTap(e) {
    const val = e.currentTarget.dataset.value
    this.setData({ difficultyFilter: val })
    this.loadLevels()
  },

  loadRegionProgress() {
    if (!this.data.userId) {
      console.log('loadRegionProgress: userId为空')
      return
    }
    console.log('loadRegionProgress: 开始加载, userId=', this.data.userId, 'dialect=', this.data.currentDialect)
    getRegionProgress(this.data.userId, this.data.currentDialect)
      .then(res => {
        console.log('loadRegionProgress: 返回结果', res)
        if (res && res.code === 200) {
          const data = res.data || []
          console.log('loadRegionProgress: 数据条数', data.length)
          data.forEach(item => {
            if (item.learned) {
              console.log('已学习区域:', item.variant)
            }
          })
          this.setData({ regionProgress: data })
        }
      })
      .catch(err => {
        console.error('加载地图进度失败', err)
      })
  },

  onRegionTap(e) {
    const { region, progress } = e.detail
    if (progress && progress.variant) {
      wx.navigateTo({
        url: '/pages/practice/sentenceLearn?dialect=' + this.data.currentDialect + '&variant=' + progress.variant
      })
    }
  },

  _navigateToPractice(level) {
    wx.navigateTo({
      url: '/pages/practice/sentenceLearn?dialect=' + this.data.currentDialect + '&sentenceId=' + level.id
    })
  },

  loadFireCount() {
    const userId = this.data.userId
    if (!userId) return
    wx.request({
      method: 'GET',
      url: require('../../utils/api.js').BASE_URL + '/checkin/status',
      data: { userId },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          this.setData({ fireCount: res.data.data.streakDays || 0 })
        }
      }
    })
  }
})
