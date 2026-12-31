package com.videoiot.controller;

import com.videoiot.common.ApiResponse;
import com.videoiot.common.BizException;
import com.videoiot.common.Db;
import com.videoiot.security.AuthContext;
import com.videoiot.service.AuditService;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/device")
public class DeviceController {
    private final Db db;
    private final AuditService audit;

    public DeviceController(Db db, AuditService audit) {
        this.db = db;
        this.audit = audit;
    }

    @GetMapping("/groups")
    public ApiResponse<List<Map<String, Object>>> groups() {
        return ApiResponse.ok(db.query("SELECT g.*, (SELECT COUNT(*) FROM device d WHERE d.group_id=g.id) device_count FROM device_group g ORDER BY g.id"));
    }

    @PostMapping("/groups")
    public ApiResponse<Map<String, Object>> addGroup(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("name", "")).trim();
        if (name.isEmpty()) throw new BizException("分组名称不能为空");
        long id = db.insert("INSERT INTO device_group(name,parent_id,remark) VALUES(?,?,?)", name, body.getOrDefault("parentId", 0), body.getOrDefault("remark", ""));
        audit.log("视频接入", "新增设备分组", name, "创建分组");
        return ApiResponse.ok(db.one("SELECT * FROM device_group WHERE id=?", id));
    }

    @DeleteMapping("/groups/{id}")
    public ApiResponse<Void> deleteGroup(@PathVariable long id) {
        long c = db.count("SELECT COUNT(*) FROM device WHERE group_id=?", id);
        if (c > 0) throw new BizException("分组下仍有设备，无法删除");
        db.update("DELETE FROM device_group WHERE id=?", id);
        audit.log("视频接入", "删除设备分组", String.valueOf(id), "删除分组");
        return ApiResponse.ok();
    }

    @GetMapping("/list")
    public ApiResponse<Map<String, Object>> list(@RequestParam(required = false) String keyword,
                                                 @RequestParam(required = false) String protocol,
                                                 @RequestParam(required = false) String status,
                                                 @RequestParam(required = false) Long groupId,
                                                 @RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (d.name LIKE ? OR d.code LIKE ? OR d.ip LIKE ?)");
            args.add("%" + keyword + "%"); args.add("%" + keyword + "%"); args.add("%" + keyword + "%");
        }
        if (protocol != null && !protocol.isBlank() && !"ALL".equals(protocol)) {
            where.append(" AND d.protocol=?"); args.add(protocol);
        }
        if (status != null && !status.isBlank() && !"ALL".equals(status)) {
            where.append(" AND d.status=?"); args.add(status);
        }
        if (groupId != null) {
            where.append(" AND d.group_id=?"); args.add(groupId);
        }
        long total = db.count("SELECT COUNT(*) FROM device d" + where, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size); pageArgs.add((page - 1) * size);
        List<Map<String, Object>> rows = db.query(
                "SELECT d.*, g.name group_name FROM device d LEFT JOIN device_group g ON g.id=d.group_id" + where +
                        " ORDER BY d.id LIMIT ? OFFSET ?", pageArgs.toArray());
        Map<String, Object> data = new HashMap<>();
        data.put("total", total);
        data.put("rows", rows);
        data.put("onlineCount", db.count("SELECT COUNT(*) FROM device WHERE status='ONLINE'"));
        data.put("offlineCount", db.count("SELECT COUNT(*) FROM device WHERE status='OFFLINE'"));
        data.put("alarmCount", db.count("SELECT COUNT(*) FROM device WHERE status='ALARM'"));
        data.put("protocolStats", db.query("SELECT protocol, COUNT(*) count FROM device GROUP BY protocol"));
        return ApiResponse.ok(data);
    }

    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable long id) {
        Map<String, Object> d = db.one("SELECT d.*, g.name group_name FROM device d LEFT JOIN device_group g ON g.id=d.group_id WHERE d.id=?", id);
        if (d == null) throw new BizException("设备不存在");
        d.put("presets", db.query("SELECT * FROM ptz_preset WHERE device_id=? ORDER BY preset_no", id));
        d.put("commands", db.query("SELECT * FROM ptz_command WHERE device_id=? ORDER BY id DESC LIMIT 10", id));
        d.put("link", db.query("SELECT * FROM link_quality WHERE device_id=? ORDER BY id DESC LIMIT 24", id));
        return ApiResponse.ok(d);
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> add(@RequestBody Map<String, Object> body) {
        String code = str(body.get("code"));
        String name = str(body.get("name"));
        if (code.isEmpty() || name.isEmpty()) throw new BizException("设备编码和名称不能为空");
        if (db.count("SELECT COUNT(*) FROM device WHERE code=?", code) > 0) throw new BizException("设备编码已存在");
        long id = db.insert("INSERT INTO device(code,name,protocol,group_id,org_id,ip,port,channel_no,stream_url,sub_stream_url,manufacturer,model,status,ptz_support,remark) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                code, name, body.getOrDefault("protocol", "RTSP"), body.getOrDefault("groupId", 1), body.getOrDefault("orgId", 1),
                body.getOrDefault("ip", ""), body.getOrDefault("port", 554), body.getOrDefault("channelNo", ""),
                body.getOrDefault("streamUrl", "rtsp://" + body.getOrDefault("ip", "127.0.0.1") + ":554/Streaming/Channels/101"),
                body.getOrDefault("subStreamUrl", "rtsp://" + body.getOrDefault("ip", "127.0.0.1") + ":554/Streaming/Channels/102"),
                body.getOrDefault("manufacturer", "海康威视"), body.getOrDefault("model", "DS-2CD3T46"),
                body.getOrDefault("status", "ONLINE"), body.getOrDefault("ptzSupport", 1), body.getOrDefault("remark", ""));
        audit.log("视频接入", "新增设备", name, "编码 " + code);
        return ApiResponse.ok(db.one("SELECT * FROM device WHERE id=?", id));
    }

    @PutMapping("/{id}")
    public ApiResponse<Map<String, Object>> update(@PathVariable long id, @RequestBody Map<String, Object> body) {
        Map<String, Object> old = db.one("SELECT * FROM device WHERE id=?", id);
        if (old == null) throw new BizException("设备不存在");
        db.update("UPDATE device SET name=?,protocol=?,group_id=?,ip=?,port=?,stream_url=?,sub_stream_url=?,manufacturer=?,model=?,ptz_support=?,remark=? WHERE id=?",
                body.getOrDefault("name", old.get("name")), body.getOrDefault("protocol", old.get("protocol")),
                body.getOrDefault("groupId", old.get("group_id")), body.getOrDefault("ip", old.get("ip")),
                body.getOrDefault("port", old.get("port")), body.getOrDefault("streamUrl", old.get("stream_url")),
                body.getOrDefault("subStreamUrl", old.get("sub_stream_url")), body.getOrDefault("manufacturer", old.get("manufacturer")),
                body.getOrDefault("model", old.get("model")), body.getOrDefault("ptzSupport", old.get("ptz_support")),
                body.getOrDefault("remark", old.get("remark")), id);
        audit.log("视频接入", "修改设备", String.valueOf(old.get("name")), "更新接入参数");
        return ApiResponse.ok(db.one("SELECT * FROM device WHERE id=?", id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable long id) {
        Map<String, Object> old = db.one("SELECT * FROM device WHERE id=?", id);
        if (old == null) throw new BizException("设备不存在");
        db.update("DELETE FROM device WHERE id=?", id);
        audit.log("视频接入", "删除设备", String.valueOf(old.get("name")), "删除设备");
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/restart")
    public ApiResponse<Map<String, Object>> restart(@PathVariable long id) {
        Map<String, Object> d = db.one("SELECT * FROM device WHERE id=?", id);
        if (d == null) throw new BizException("设备不存在");
        db.update("INSERT INTO ptz_command(device_id,command,param,operator) VALUES(?,?,?,?)", id, "REBOOT", "远程重启", AuthContext.username());
        db.update("UPDATE device SET last_heartbeat=? WHERE id=?", LocalDateTime.now(), id);
        audit.log("远程控制", "设备重启", String.valueOf(d.get("name")), "执行远程重启");
        Map<String, Object> res = new HashMap<>();
        res.put("ok", true);
        res.put("message", "重启指令已下发");
        return ApiResponse.ok(res);
    }

    @PostMapping("/{id}/ptz")
    public ApiResponse<Map<String, Object>> ptz(@PathVariable long id, @RequestBody Map<String, Object> body) {
        Map<String, Object> d = db.one("SELECT * FROM device WHERE id=?", id);
        if (d == null) throw new BizException("设备不存在");
        String cmd = str(body.get("command"));
        String param = str(body.get("param"));
        int speed = body.get("speed") == null ? 5 : ((Number) body.get("speed")).intValue();
        if (cmd.isEmpty()) throw new BizException("控制指令不能为空");
        db.update("INSERT INTO ptz_command(device_id,command,param,speed,operator) VALUES(?,?,?,?,?)", id, cmd, param, speed, AuthContext.username());
        audit.log("远程控制", "云台控制", String.valueOf(d.get("name")), cmd + " " + param + " 速度" + speed);
        Map<String, Object> res = new HashMap<>();
        res.put("ok", true);
        res.put("command", cmd);
        res.put("message", "云台指令已执行");
        return ApiResponse.ok(res);
    }

    @PostMapping("/{id}/presets")
    public ApiResponse<Map<String, Object>> addPreset(@PathVariable long id, @RequestBody Map<String, Object> body) {
        int no = body.get("presetNo") == null ? 1 : ((Number) body.get("presetNo")).intValue();
        String name = str(body.get("name"));
        if (name.isEmpty()) throw new BizException("预置位名称不能为空");
        long pid = db.insert("INSERT INTO ptz_preset(device_id,preset_no,name) VALUES(?,?,?)", id, no, name);
        audit.log("远程控制", "设置预置位", String.valueOf(id), name);
        return ApiResponse.ok(db.one("SELECT * FROM ptz_preset WHERE id=?", pid));
    }

    @PostMapping("/{id}/presets/{presetId}/call")
    public ApiResponse<Map<String, Object>> callPreset(@PathVariable long id, @PathVariable long presetId) {
        Map<String, Object> p = db.one("SELECT * FROM ptz_preset WHERE id=? AND device_id=?", presetId, id);
        if (p == null) throw new BizException("预置位不存在");
        db.update("INSERT INTO ptz_command(device_id,command,param,operator) VALUES(?,?,?,?)", id, "PRESET_CALL", String.valueOf(p.get("name")), AuthContext.username());
        audit.log("远程控制", "调用预置位", String.valueOf(p.get("name")), "调用成功");
        Map<String, Object> res = new HashMap<>();
        res.put("ok", true);
        return ApiResponse.ok(res);
    }

    @PostMapping("/{id}/stream")
    public ApiResponse<Map<String, Object>> stream(@PathVariable long id, @RequestBody Map<String, Object> body) {
        Map<String, Object> d = db.one("SELECT * FROM device WHERE id=?", id);
        if (d == null) throw new BizException("设备不存在");
        String type = str(body.get("streamType")).isEmpty() ? "MAIN" : str(body.get("streamType"));
        String url = "MAIN".equals(type) ? String.valueOf(d.get("stream_url")) : String.valueOf(d.get("sub_stream_url"));
        long sid = db.insert("INSERT INTO stream_session(device_id,stream_type,protocol,url,viewer) VALUES(?,?,?,?,?)",
                id, type, body.getOrDefault("protocol", "WEBRTC"), url, AuthContext.username());
        audit.log("实时视频预览", "获取流地址", String.valueOf(d.get("name")), type + " " + url);
        Map<String, Object> res = new HashMap<>();
        res.put("sessionId", sid);
        res.put("streamType", type);
        res.put("url", url);
        res.put("protocol", body.getOrDefault("protocol", "WEBRTC"));
        res.put("playUrl", "/api/screen/stream/" + id + "?type=" + type);
        return ApiResponse.ok(res);
    }

    @PostMapping("/{id}/snapshot")
    public ApiResponse<Map<String, Object>> snapshot(@PathVariable long id, @RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> d = db.one("SELECT * FROM device WHERE id=?", id);
        if (d == null) throw new BizException("设备不存在");
        String fileName = "snap_" + id + "_" + System.currentTimeMillis() + ".jpg";
        long sid = db.insert("INSERT INTO snapshot(device_id,file_name,image_path,source,operator) VALUES(?,?,?,?,?)",
                id, fileName, "/data/video-platform/snapshots/" + fileName, "ORIGINAL", AuthContext.username());
        audit.log("实时视频预览", "截图取证", String.valueOf(d.get("name")), "保存为 " + fileName);
        Map<String, Object> res = new HashMap<>();
        res.put("snapshotId", sid);
        res.put("fileName", fileName);
        res.put("message", "截图已保存为取证材料");
        return ApiResponse.ok(res);
    }

    @PostMapping("/{id}/heartbeat")
    public ApiResponse<Void> heartbeat(@PathVariable long id) {
        db.update("UPDATE device SET last_heartbeat=?, status='ONLINE' WHERE id=?", LocalDateTime.now(), id);
        return ApiResponse.ok();
    }

    private String str(Object o) { return o == null ? "" : String.valueOf(o).trim(); }
}
