@Entry
@ComponentV2
struct Index {
  private paths: NavPathStack = new NavPathStack()

  build() {
    Navigation(this.paths) {
      Text('CampusBridge')
    }.title('对话')
  }
}
