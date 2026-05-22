Page({
  data: {
    id: null,
    title: '',
    videoUrl: '',
    coverUrl: '',
    posterUrl: ''
  },

  onLoad(options) {
    const videoUrl = decodeURIComponent(options.videoUrl || '')
    const coverUrl = decodeURIComponent(options.coverUrl || '')
    let posterUrl = coverUrl || ''
    if (!posterUrl && videoUrl && videoUrl.includes('myqcloud.com')) {
      posterUrl = videoUrl + '?ci-process=snapshot&time=0'
    }
    this.setData({
      id: options.id,
      title: decodeURIComponent(options.title || ''),
      videoUrl: videoUrl,
      coverUrl: coverUrl,
      posterUrl: posterUrl
    })
  },

  onBack() {
    wx.navigateBack()
  }
})
