import QtQuick
import QtQuick.Controls

ComboBox {
    id: selector
    required property Theme theme
    font.family: theme.textFont
    font.pixelSize: 13
    implicitHeight: 40
    leftPadding: 11
    rightPadding: 28
    hoverEnabled: true

    contentItem: Text {
        text: selector.displayText
        elide: Text.ElideRight
        verticalAlignment: Text.AlignVCenter
        font: selector.font
        color: selector.enabled ? selector.theme.ink : selector.theme.muted
    }

    indicator: Text {
        text: "⌄"
        x: selector.width - width - 11
        y: (selector.height - height) / 2 - 2
        color: selector.theme.muted
        font.family: selector.theme.textFont
        font.pixelSize: 17
    }

    background: Rectangle {
        radius: 9
        color: selector.pressed ? selector.theme.cool : selector.theme.field
        border.color: selector.visualFocus || selector.popup.visible ? selector.theme.green : selector.theme.line
    }

    ToolTip.visible: hovered && !popup.visible && displayText.length > 23
    ToolTip.text: displayText
}
