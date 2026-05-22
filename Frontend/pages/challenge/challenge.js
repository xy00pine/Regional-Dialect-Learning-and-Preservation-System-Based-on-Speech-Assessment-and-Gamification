// 方言挑战页 - 录音评测+解锁方言变体
const app = getApp()
const api = require('../../utils/api')

Page({
  data: {
    userId: null,
    dialect: 'henan',
    currentSentence: null,
    sentenceIndex: 0,
    sentences: [],
    isRecording: false,
    recordingTime: 0,
    maxRecordTime: 60,
    audioPath: null,
    result: null,
    showResult: false,
    loading: false,
    unlockedVariants: [],
    totalVariants: 15
  },

  onLoad(options) {
    // userId优先从缓存取，兜底用globalData
    let userId = wx.getStorageSync('userId')
    if (!userId) {
      userId = app.globalData.userId
    }
    if (!userId) {
      wx.showToast({ title: '请先登录', icon: 'none' })
      return
    }
    this.setData({ userId: userId })
    if (options.dialect) {
      this.setData({ dialect: decodeURIComponent(options.dialect) })
    }
    this.loadSentences()
    this.loadUnlockedVariants()
  },

  loadSentences() {
    api.getSentenceList(this.data.userId, this.data.dialect, null).then(res => {
      if (res.code === 200 && res.data) {
        if (res.data.length === 0) {
          wx.showToast({ title: '暂无例句数据', icon: 'none' })
        }
        this.setData({ 
          sentences: res.data,
          sentenceIndex: 0
        })
        this.loadCurrentSentence()
      } else {
        wx.showToast({ title: res.message || '加载例句失败', icon: 'none' })
      }
    }).catch(err => {
      wx.showToast({ title: '加载例句失败', icon: 'none' })
    })
  },

  loadCurrentSentence() {
    const { sentences, sentenceIndex } = this.data
    if (sentences.length > 0 && sentenceIndex < sentences.length) {
      this.setData({
        currentSentence: sentences[sentenceIndex],
        result: null,
        showResult: false,
        audioPath: null
      })
    }
  },

  // 查询已解锁的方言变体
  loadUnlockedVariants() {
    if (!this.data.userId) return
    api.getUnlockedVariants(this.data.userId).then(res => {
      if (res.code === 200 && res.data) {
        this.setData({ unlockedVariants: res.data })
      }
    }).catch(() => {})
  },

  prevSentence() {
    if (this.data.sentenceIndex > 0) {
      this.setData({ sentenceIndex: this.data.sentenceIndex - 1 })
      this.loadCurrentSentence()
    }
  },

  nextSentence() {
    if (this.data.sentenceIndex < this.data.sentences.length - 1) {
      this.setData({ sentenceIndex: this.data.sentenceIndex + 1 })
      this.loadCurrentSentence()
    }
  },

  startRecord() {
    if (this.data.isRecording) return
    // 懒初始化录音管理器
    if (!this.recorderManager) {
      this.recorderManager = wx.getRecorderManager()
      this.recorderManager.onStart(() => {
        this.setData({ 
          isRecording: true, 
          recordingTime: 0,
          audioPath: null,
          result: null,
          showResult: false
        })
        this.startTimer()
      })
      this.recorderManager.onStop((res) => {
        this.setData({ 
          isRecording: false,
          audioPath: res.tempFilePath
        })
        this.stopTimer()
      })
    }
    this.recorderManager.start({
      format: 'mp3',
      sampleRate: 16000,
      numberOfChannels: 1,
      maxDuration: 60000
    })
  },

  stopRecord() {
    if (!this.data.isRecording) return
    if (this.recorderManager) {
      this.recorderManager.stop()
    }
  },

  // 录音计时，到上限自动停止
  startTimer() {
    this.timer = setInterval(() => {
      const time = this.data.recordingTime + 1
      this.setData({ recordingTime: time })
      if (time >= this.data.maxRecordTime) {
        this.stopRecord()
      }
    }, 1000)
  },

  stopTimer() {
    if (this.timer) {
      clearInterval(this.timer)
      this.timer = null
    }
  },

  // 回放刚才录的音
  playRecord() {
    if (!this.data.audioPath) return
    if (this._playAudio) {
      this._playAudio.destroy()
      this._playAudio = null
    }
    this._playAudio = wx.createInnerAudioContext()
    this._playAudio.src = this.data.audioPath
    this._playAudio.onEnded(() => {
      this._playAudio.destroy()
      this._playAudio = null
    })
    this._playAudio.onError(() => {
      this._playAudio.destroy()
      this._playAudio = null
    })
    this._playAudio.play()
  },

  // 提交挑战评测
  submitChallenge() {
    if (!this.data.audioPath) {
      wx.showToast({ title: '请先录音', icon: 'none' })
      return
    }
    if (!this.data.currentSentence) {
      wx.showToast({ title: '请等待例句加载', icon: 'none' })
      return
    }

    this.setData({ loading: true })

    api.submitChallenge(
      this.data.userId,
      this.data.currentSentence.id,
      'all',
      this.data.audioPath
    ).then(data => {
      this.setData({
        result: data.data,
        showResult: true
      })
      // 评测完刷新解锁状态
      this.loadUnlockedVariants()
    }).catch(err => {
      wx.showToast({ title: err.message || '评测失败', icon: 'none' })
    }).finally(() => {
      this.setData({ loading: false })
    })
  },

  retry() {
    this.setData({
      audioPath: null,
      result: null,
      showResult: false
    })
  },

  goToNext() {
    this.nextSentence()
  },

  viewAchievements() {
    wx.navigateTo({ url: '/pages/achievement/achievement' })
  },

  onUnload() {
    this.stopTimer()
  }
})
