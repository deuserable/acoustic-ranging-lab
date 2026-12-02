import QtQuick
import QtQuick.Controls
import QtQuick.Layouts

ApplicationWindow {
    id: window
    required property var controller
    title: "声波测距 · 电脑锚节点"
    visible: true
    width: Math.min(1160, Screen.desktopAvailableWidth - 34)
    height: Math.min(820, Screen.desktopAvailableHeight - 42)
    minimumWidth: 610
    minimumHeight: 510
    color: colors.canvas
    font.family: colors.textFont

    Theme { id: colors }

    onClosing: function(event) { event.accepted = controller.requestClose() }
    Connections {
        target: window.controller
        function onReadyToClose() { window.close() }
    }

    component UiText: Label {
        font.family: colors.textFont
        font.pixelSize: 13
        color: colors.ink
    }

    component Metric: ColumnLayout {
        id: metric
        required property string caption
        required property string reading
        required property string unit
        property int size: 59
        spacing: 4
        UiText {
            text: metric.caption
            color: colors.subduedOnDark
            font.pixelSize: 13
        }
        RowLayout {
            spacing: 8
            Label {
                text: metric.reading
                font.family: colors.digits
                font.weight: Font.DemiBold
                font.pixelSize: metric.size
                color: colors.textOnDark
            }
            UiText {
                text: metric.unit
                color: colors.subduedOnDark
                font.family: colors.digits
                font.pixelSize: 17
                Layout.alignment: Qt.AlignBottom
                Layout.bottomMargin: metric.size >= 50 ? 11 : 7
            }
        }
    }

    header: Rectangle {
        color: colors.paper
        implicitHeight: 77
        Rectangle { width: parent.width; height: 1; color: colors.line; anchors.bottom: parent.bottom }
        RowLayout {
            anchors.fill: parent
            anchors.leftMargin: 25
            anchors.rightMargin: 25
            spacing: 12
            Rectangle {
                Layout.preferredWidth: 43
                Layout.preferredHeight: 43
                radius: 12
                color: colors.dark
                Row {
                    anchors.centerIn: parent
                    spacing: 3
                    Repeater {
                        model: [9, 17, 24, 15, 8]
                        delegate: Rectangle {
                            required property int modelData
                            width: 3
                            height: modelData
                            radius: 2
                            color: colors.mint
                            y: (24 - height) / 2
                        }
                    }
                }
            }
            ColumnLayout {
                spacing: 2
                UiText { text: "声波测距"; font.pixelSize: 22; font.weight: Font.DemiBold }
                UiText { text: "电脑锚节点"; color: colors.muted; font.pixelSize: 12 }
            }
            Item { Layout.fillWidth: true }
            Rectangle {
                id: badge
                Layout.preferredHeight: 30
                Layout.preferredWidth: connectionBadge.implicitWidth + 22
                radius: height / 2
                color: window.controller.connected ? colors.cool : colors.field
                border.color: colors.line
                Row {
                    id: connectionBadge
                    anchors.centerIn: parent
                    spacing: 6
                    Rectangle {
                        width: 6
                        height: 6
                        radius: 3
                        anchors.verticalCenter: parent.verticalCenter
                        color: window.controller.connected ? colors.green : colors.soft
                    }
                    UiText {
                        text: window.controller.connected ? "已连接" : window.controller.connection
                        font.pixelSize: 11
                        color: window.controller.connected ? colors.green : colors.muted
                    }
                }
                HoverHandler { id: showDevice }
                ToolTip.visible: showDevice.hovered && window.controller.connected
                ToolTip.text: window.controller.connection
            }
            ColumnLayout {
                Layout.fillWidth: false
                Layout.leftMargin: 6
                Layout.preferredWidth: 157
                spacing: 2
                UiText { text: "手机连接 IP"; color: colors.muted; font.pixelSize: 11 }
                UiText {
                    text: window.controller.address || "暂无 IPv4"
                    font.family: window.controller.address ? colors.mono : colors.textFont
                    font.pixelSize: 13
                    font.weight: Font.DemiBold
                    elide: Text.ElideRight
                    Layout.fillWidth: true
                    ToolTip.visible: ipHover.hovered && window.controller.address.length > 16
                    ToolTip.text: window.controller.address
                    HoverHandler { id: ipHover }
                }
            }
            ActionButton {
                id: copyIp
                theme: colors
                text: copied.running ? "已复制" : "复制"
                implicitHeight: 34
                enabled: window.controller.address.length > 0
                onClicked: {
                    window.controller.copyAddress()
                    copied.restart()
                }
                Timer { id: copied; interval: 1400 }
            }
        }
    }

    ScrollView {
        id: shell
        anchors.fill: parent
        clip: true
        contentWidth: availableWidth
        contentHeight: dashboard.implicitHeight + 44
        ScrollBar.horizontal.policy: ScrollBar.AlwaysOff

        Item {
            width: shell.availableWidth
            height: shell.contentHeight
            GridLayout {
                id: dashboard
                readonly property bool split: width >= 908
                anchors.top: parent.top
                anchors.topMargin: 22
                anchors.horizontalCenter: parent.horizontalCenter
                width: Math.min(1210, parent.width - 48)
                columns: split ? 2 : 1
                columnSpacing: 16
                rowSpacing: 16

                ColumnLayout {
                    Layout.fillWidth: true
                    Layout.minimumWidth: 0
                    Layout.preferredWidth: 660
                    Layout.alignment: Qt.AlignTop
                    spacing: 14

                    Rectangle {
                        id: hero
                        Layout.fillWidth: true
                        implicitHeight: liveContent.implicitHeight + 42
                        radius: 18
                        color: colors.dark
                        ColumnLayout {
                            id: liveContent
                            anchors.top: parent.top
                            anchors.left: parent.left
                            anchors.right: parent.right
                            anchors.topMargin: 21
                            anchors.leftMargin: 24
                            anchors.rightMargin: 24
                            spacing: 12
                            Item {
                                Layout.fillWidth: true
                                implicitHeight: Math.max(distanceMetric.implicitHeight, rateMetric.implicitHeight)
                                Metric {
                                    id: distanceMetric
                                    caption: "最近有效距离"
                                    reading: window.controller.distance
                                    unit: "m"
                                    anchors.left: parent.left
                                    anchors.verticalCenter: parent.verticalCenter
                                }
                                Rectangle {
                                    width: 1
                                    height: parent.height - 18
                                    anchors.right: rateMetric.left
                                    anchors.rightMargin: 22
                                    anchors.verticalCenter: parent.verticalCenter
                                    color: "#416359"
                                }
                                Metric {
                                    id: rateMetric
                                    caption: "手机有效刷新率"
                                    reading: window.controller.rate
                                    unit: "Hz"
                                    size: 34
                                    width: 172
                                    anchors.right: parent.right
                                    anchors.verticalCenter: parent.verticalCenter
                                }
                            }
                            Rectangle { Layout.fillWidth: true; Layout.preferredHeight: 1; color: "#416359" }
                            RowLayout {
                                Layout.fillWidth: true
                                spacing: 8
                                Rectangle {
                                    Layout.preferredWidth: 7
                                    Layout.preferredHeight: 7
                                    radius: 4
                                    color: window.controller.busy ? colors.mint : "#6c9284"
                                }
                                UiText {
                                    text: window.controller.status
                                    color: colors.textOnDark
                                    font.pixelSize: 13
                                    wrapMode: Text.Wrap
                                    Layout.fillWidth: true
                                    objectName: "sessionStatus"
                                }
                                UiText {
                                    visible: window.controller.steps.length > 0
                                    text: window.controller.steps.filter(function(step) { return step !== 0 }).length + " / 10 轮"
                                    color: colors.subduedOnDark
                                    font.pixelSize: 12
                                }
                            }
                            RowLayout {
                                Layout.fillWidth: true
                                visible: window.controller.steps.length > 0
                                spacing: 5
                                Repeater {
                                    model: window.controller.steps
                                    delegate: Rectangle {
                                        required property int modelData
                                        Layout.fillWidth: true
                                        Layout.preferredHeight: 5
                                        radius: 3
                                        color: modelData > 0 ? colors.mint : modelData < 0 ? colors.warnOnDark : "#416359"
                                    }
                                }
                            }
                        }
                    }
                    RowLayout {
                        Layout.fillWidth: true
                        spacing: 8
                        ActionButton {
                            theme: colors
                            objectName: "listenButton"
                            tone: "primary"
                            text: window.controller.listening ? "正在监听" : "开始监听"
                            enabled: !window.controller.listening && !window.controller.closing
                            onClicked: window.controller.listen(settings.values())
                        }
                        ActionButton {
                            theme: colors
                            objectName: "stopButton"
                            tone: "danger"
                            text: window.controller.stopping ? "正在结束…" : "停止本次测距"
                            enabled: window.controller.busy && !window.controller.stopping && !window.controller.closing
                            onClicked: window.controller.stop()
                        }
                        Item { Layout.fillWidth: true }
                        UiText {
                            text: "TCP " + window.controller.port
                            color: colors.muted
                            font.family: colors.mono
                            font.pixelSize: 11
                            Layout.rightMargin: 3
                        }
                    }
                    Rectangle {
                        id: noticeBox
                        Layout.fillWidth: true
                        visible: !window.controller.noticeInSettings && window.controller.notice.length > 0
                        implicitHeight: noticeText.implicitHeight + 18
                        radius: 9
                        color: window.controller.noticeError ? colors.errorSurface : colors.cool
                        UiText {
                            id: noticeText
                            text: window.controller.notice
                            color: window.controller.noticeError ? colors.error : colors.green
                            anchors.fill: parent
                            anchors.margins: 9
                            wrapMode: Text.Wrap
                        }
                    }

                    Rectangle {
                        id: recordCard
                        Layout.fillWidth: true
                        implicitHeight: table.implicitHeight + 36
                        radius: 18
                        color: colors.paper
                        border.color: colors.line
                        readonly property int roundWidth: width < 570 ? 48 : 58
                        readonly property int valueWidth: width < 570 ? 84 : 103

                        ColumnLayout {
                            id: table
                            anchors.top: parent.top
                            anchors.left: parent.left
                            anchors.right: parent.right
                            anchors.margins: 18
                            spacing: 0
                            RowLayout {
                                Layout.fillWidth: true
                                spacing: 10
                                UiText { text: "测距记录"; font.pixelSize: 19; font.weight: Font.DemiBold }
                                UiText {
                                    text: window.controller.preview
                                    color: colors.muted
                                    elide: Text.ElideRight
                                    font.pixelSize: 11
                                    Layout.fillWidth: true
                                }
                                ActionButton {
                                    theme: colors
                                    objectName: "openResultsButton"
                                    text: "打开结果目录"
                                    implicitHeight: 33
                                    onClicked: window.controller.openResults()
                                }
                            }
                            Rectangle {
                                Layout.fillWidth: true
                                Layout.preferredHeight: 34
                                Layout.topMargin: 13
                                color: colors.field
                                radius: 7
                                RowLayout {
                                    anchors.fill: parent
                                    anchors.leftMargin: 10
                                    anchors.rightMargin: 10
                                    spacing: 5
                                    UiText { text: "轮次"; color: colors.muted; Layout.preferredWidth: recordCard.roundWidth }
                                    UiText { text: "距离 (m)"; color: colors.muted; Layout.preferredWidth: recordCard.valueWidth }
                                    UiText { text: "绝对误差 (m)"; color: colors.muted; Layout.preferredWidth: recordCard.valueWidth }
                                    UiText { text: "结果"; color: colors.muted; Layout.fillWidth: true }
                                }
                            }
                            ListView {
                                id: logList
                                objectName: "historyList"
                                Layout.fillWidth: true
                                Layout.preferredHeight: dashboard.split ? 324 : Math.max(106, Math.min(238, count * 39))
                                model: window.controller.history
                                clip: true
                                boundsBehavior: Flickable.StopAtBounds
                                ScrollBar.vertical: ScrollBar { policy: ScrollBar.AsNeeded }
                                delegate: Rectangle {
                                    id: entry
                                    required property int index
                                    required property string turn
                                    required property string distanceText
                                    required property string errorText
                                    required property string outcome
                                    required property string detail
                                    required property bool valid
                                    width: logList.width
                                    height: 39
                                    color: "transparent"
                                    Rectangle { anchors.bottom: parent.bottom; width: parent.width; height: 1; color: colors.line }
                                    RowLayout {
                                        anchors.fill: parent
                                        anchors.leftMargin: 10
                                        anchors.rightMargin: 15
                                        spacing: 5
                                        UiText {
                                            text: entry.turn
                                            font.family: colors.digits
                                            color: colors.muted
                                            Layout.preferredWidth: recordCard.roundWidth
                                        }
                                        UiText {
                                            text: entry.distanceText
                                            font.family: colors.digits
                                            font.weight: Font.DemiBold
                                            Layout.preferredWidth: recordCard.valueWidth
                                        }
                                        UiText {
                                            text: entry.errorText
                                            font.family: colors.digits
                                            color: colors.muted
                                            Layout.preferredWidth: recordCard.valueWidth
                                        }
                                        UiText {
                                            text: entry.valid ? entry.outcome : entry.detail
                                            color: entry.valid ? colors.green : colors.error
                                            Layout.fillWidth: true
                                            elide: Text.ElideRight
                                            ToolTip.visible: entryHover.hovered && !entry.valid
                                            ToolTip.text: entry.detail
                                            HoverHandler { id: entryHover }
                                        }
                                    }
                                }
                                UiText {
                                    anchors.centerIn: parent
                                    visible: logList.count === 0
                                    text: "暂无测距记录"
                                    color: colors.muted
                                    font.pixelSize: 14
                                }
                            }
                        }
                    }
                }

                ExperimentSettings {
                    id: settings
                    theme: colors
                    controller: window.controller
                    Layout.fillWidth: !dashboard.split
                    Layout.preferredWidth: 360
                    Layout.alignment: Qt.AlignTop
                }
            }
        }
    }
}
