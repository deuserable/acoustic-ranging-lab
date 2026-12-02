import QtQuick
import QtQuick.Controls

Button {
    id: button
    required property Theme theme
    property string tone: "neutral"
    font.family: theme.textFont
    font.pixelSize: 13
    font.weight: Font.DemiBold
    implicitHeight: 40
    leftPadding: 15
    rightPadding: 15
    topPadding: 8
    bottomPadding: 8
    hoverEnabled: true

    contentItem: Text {
        text: button.text
        font: button.font
        color: !button.enabled ? button.theme.soft
             : button.tone === "primary" ? "white"
             : button.tone === "danger" ? button.theme.error : button.theme.ink
        horizontalAlignment: Text.AlignHCenter
        verticalAlignment: Text.AlignVCenter
    }

    background: Rectangle {
        radius: 9
        color: !button.enabled ? button.theme.field
             : button.tone === "primary" ? (button.down ? "#194a3d" : button.hovered ? "#1c5848" : button.theme.green)
             : button.tone === "danger" ? (button.hovered ? "#f6ded5" : button.theme.errorSurface)
             : button.hovered || button.down ? button.theme.cool : button.theme.paper
        border.width: button.visualFocus ? 2 : 1
        border.color: button.visualFocus ? "#519f84"
                    : button.enabled && button.tone === "primary" ? color : button.theme.line
    }
}
