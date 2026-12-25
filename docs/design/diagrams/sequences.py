"""Run with Python and Pillow on Windows. Each row is sender, receiver, message."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

charts = {
    "create-task": ("01   创建独立任务", ["任务编辑器", "CreateTaskUseCase", "TaskRepository", "Room / SQLite"], [
        (0,1,"提交标题、截止项与稳定 ID"), (1,1,"去空白并检查 UTF-16 长度"),
        (0,0,"校验失败 · 显示字段错误并结束"), (1,2,"create(task)"),
        (2,3,"事务写任务，账号库同时写发件箱"), (3,2,"提交结果"),
        (2,0,"失败 · 回滚并保留输入"), (2,1,"成功 · 保存状态和任务 ID"),
        (1,0,"按 ID 更新列表并关闭编辑器")]),
    "schedule-check": ("02   安排时段与复查例外", ["日历", "排期用例", "排期服务", "事务存储"], [
        (0,1,"提交候选时段"), (1,2,"checkConflicts(input)"), (2,3,"读取截止项和本人日程"),
        (3,2,"返回相交记录及版本"), (2,0,"显示重叠项和截止警告"),
        (0,1,"分别确认例外"), (1,2,"saveSession(input, proof)"), (2,3,"事务内核对版本并重查"),
        (2,0,"例外变化 · 返回最新警告，保留输入"), (2,3,"通过 · 保存选中时段并提交"),
        (3,0,"刷新日历")]),
    "complete-task": ("03   完成任务与恢复", ["任务详情", "任务服务", "排期构件", "事务存储"], [
        (0,1,"完成 · v7 / CANCEL_FUTURE"), (1,3,"开启事务，校验资格并锁定任务"),
        (3,1,"读取当前版本"), (1,0,"版本冲突 · 回滚并返回最新版本"),
        (1,2,"按本人和完成时刻处理"), (2,3,"截短执行段，取消未来段"),
        (1,3,"更新任务并提交"), (1,0,"写入失败 · 全部回滚，保留原状态"),
        (1,0,"成功 · 版本 8 和处理计数"), (0,1,"reopen(id, 8)"),
        (1,3,"仅恢复任务至待办"), (1,0,"成功 · 返回版本 9")]),
    "sync-retry": ("04   重连与回执恢复", ["Windows", "账号库", "同步服务", "业务服务"], [
        (0,2,"核对可访问范围"), (2,0,"返回授权及失效范围"), (0,1,"清理失效范围，读取就绪操作"),
        (0,2,"push(operations)"), (2,3,"逐项核权并检查版本"), (3,2,"提交变更与回执"),
        (0,2,"响应丢失 · 按原操作号查回执"), (2,0,"返回逐项结果"),
        (0,1,"确认成功项，隔离冲突输入"), (0,2,"按范围及游标拉取"), (2,0,"变化页和下一游标"),
        (0,1,"同一事务合并数据并推进游标")])
}

def render(key, title, actors, rows):
    image = Image.new("RGB", (1440, 194 + 78 * len(rows)), "white")
    d = ImageDraw.Draw(image)
    font = ImageFont.truetype("msyh.ttc", 23)
    bold = ImageFont.truetype("msyhbd.ttc", 26)
    d.text((40,22), title, font=bold, fill="#193854")
    xs = [180,540,900,1260]
    for x, name in zip(xs, actors):
        d.rounded_rectangle((x-158,82,x+158,140),10,"#e6f1fa")
        d.text((x,110),name,anchor="mm",font=font,fill="#193854")
        for y in range(140,image.height-24,16):
            d.line((x,y,x,y+8),fill="#adc4d4",width=2)
    for i,(a,b,msg) in enumerate(rows):
        y = 209+i*78
        color = "#9c5020" if "·" in msg and "成功" not in msg and "通过" not in msg else "#146c67" if a>b else "#22598a"
        x,z = xs[a],xs[b]
        if a==b:
            d.rounded_rectangle((x-168,y-53,x+168,y+2),10,"#fff5e8")
        else:
            sign = 1 if z>x else -1
            d.line((x,y,z,y),color,3)
            d.polygon([(z,y),(z-sign*15,y-8),(z-sign*15,y+8)],color)
        assert d.textlength(msg,font=font)<max(336,abs(x-z)), msg
        d.text(((x+z)//2,y-26),msg,font=font,anchor="mm",fill=color,stroke_width=3,stroke_fill="white")
    image.save(Path(__file__).with_name(key+".png"))

if __name__ == "__main__":
    for name, data in charts.items():
        render(name, *data)
