import QtQuick
import QtQuick.Controls
import QtQuick.Layouts

ColumnLayout {
    id: field
    required property Theme theme
    required property string label
    required property string unit
    property alias value: input.text
    spacing: 6

    Label {
        text: field.label
        font.family: field.theme.textFont
        font.pixelSize: 12
        color: field.theme.muted
        Layout.fillWidth: true
    }

    TextField {
        id: input
        Layout.fillWidth: true
        implicitHeight: 40
        font.family: field.theme.digits
        font.pixelSize: 15
        leftPadding: 11
        rightPadding: units.width + 22
        inputMethodHints: Qt.ImhFormattedNumbersOnly
        selectByMouse: true
        color: field.theme.ink
        selectionColor: field.theme.green
        selectedTextColor: "white"
        Accessible.name: field.label + " (" + field.unit + ")"

        background: Rectangle {
            radius: 9
            color: field.theme.field
            border.color: input.activeFocus ? field.theme.green : field.theme.line
        }

        Label {
            id: units
            text: field.unit
            font.family: field.theme.digits
            font.pixelSize: 12
            color: field.theme.soft
            anchors.right: parent.right
            anchors.rightMargin: 11
            anchors.verticalCenter: parent.verticalCenter
        }
    }
}
