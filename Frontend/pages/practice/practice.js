// 关卡练习页 - 早期版本的发音练习入口（基于levelId）
const api = require('../../utils/api.js')
const recorder = wx.getRecorderManager()
let innerAudioContext = null

Page({
  data: {
    userId: null,
    levelId: null,
    title: '',
    dialectText: '',
    audioUrl: '',
    uploading: false,
    hasResult: false,
    result: {}
  },

  onLoad(options) {
    const app = getApp()
    this.setData({
      userId: app.globalData && app.globalData.userId,
      levelId: options.levelId,
      title: decodeURIComponent(options.title || ''),
      dialectText: decodeURIComponent(options.dialectText || ''),
      audioUrl: decodeURIComponent(options.audioUrl || '')
    })
    innerAudioContext = wx.createInnerAudioContext()
    recorder.onStop((res) => {
      this.onRecorderStop(res)
    })
  },

  onUnload() {
    if (innerAudioContext) {
      innerAudioContext.destroy()
      innerAudioContext = null
    }
  },

  // 播放标准发音示范
  onPlayStandard() {
    if (!this.data.audioUrl) {
      wx.showToast({ title: '暂无标准音，可直接练习', icon: 'none' })
      return
    }
    const baseUrl = api.BASE_URL
    
    let audioSrc = this.data.audioUrl
    if (!audioSrc.startsWith('http')) {
      if (audioSrc.startsWith('/api')) {
        audioSrc = baseUrl.replace(/\/api$/, '') + audioSrc
      } else {
        audioSrc = baseUrl.replace(/\/api$/, '') + audioSrc
      }
    }
    innerAudioContext.src = audioSrc
    innerAudioContext.play()
  },

  onRecordStart() {
    if (!this.data.userId) {
      wx.showToast({ title: '用户未就绪', icon: 'none' })
      return
    }
    // 录音前先停掉正在播放的音频
    if (innerAudioContext) {
      innerAudioContext.stop()
    }
    recorder.start({
      format: 'mp3',
      duration: 60000
    })
    wx.showToast({ title: '录音中...', icon: 'none', duration: 1000 })
  },

  onRecordStop() {
    recorder.stop()
  },

  onRecorderStop(res) {
    const tempFilePath = res.tempFilePath
    this.uploadAudio(tempFilePath)
  },

  // 上传录音到后端评分
  uploadAudio(tempFilePath) {
    const app = getApp()
    const baseUrl = api.BASE_URL
    this.setData({ uploading: true, hasResult: false })
    wx.uploadFile({
      url: baseUrl + '/pronunciation/submit',
      filePath: tempFilePath,
      name: 'audio',
      formData: {
        userId: String(this.data.userId),
        levelId: String(this.data.levelId)
      },
      success: (res) => {
        try {
          const raw = typeof res.data === 'string' ? JSON.parse(res.data) : res.data
          if (raw.code === 200) {
            const data = raw.data || {}
            this.setData({
              hasResult: true,
              result: {
                score: data.score,
                feedback: data.feedback,
                coinEarned: data.coinEarned,
                currentCoin: data.currentCoin,
                passed: data.passed
              }
            })
            if (app.globalData) {
              app.globalData.coin = data.currentCoin
            }
          } else {
            wx.showToast({ title: raw.message || '评分失败', icon: 'none' })
          }
        } catch (e) {
          wx.showToast({ title: '解析结果失败', icon: 'none' })
        }
      },
      fail: () => {
        wx.showToast({ title: '上传失败', icon: 'none' })
      },
      complete: () => {
        this.setData({ uploading: false })
      }
    })
  },

  onRetry() {
    this.setData({
      hasResult: false,
      result: {}
    })
  },

  onBack() {
    wx.navigateBack()
  }
})
