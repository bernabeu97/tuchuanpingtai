package com.videoiot.service;

import com.videoiot.common.Db;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 首次启动初始化基础数据与演示数据（幂等：已存在数据则跳过）
 */
@Component
@Order(1)
public class SeedService implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(SeedService.class);
    private final Db db;

    public SeedService(Db db) {
        this.db = db;
    }

    @Override
    public void run(String... args) {
        try {
            if (db.count("SELECT COUNT(*) FROM sys_user") > 0) {
                log.info("基础数据已存在，跳过初始化");
                return;
            }
            seedAll();
            log.info("初始化演示数据完成");
        } catch (Exception e) {
            log.error("初始化数据失败", e);
        }
    }

    private void seedAll() {
        LocalDateTime now = LocalDateTime.now();

        // 组织
        long orgRoot = db.insert("INSERT INTO sys_org(parent_id,name,code,leader,sort,status) VALUES(0,'集团总部','HQ','张总',1,1)");
        long orgOps = db.insert("INSERT INTO sys_org(parent_id,name,code,leader,sort,status) VALUES(?,'运维中心','OPS','李运维',2,1)", orgRoot);
        long orgSec = db.insert("INSERT INTO sys_org(parent_id,name,code,leader,sort,status) VALUES(?,'安全合规部','SEC','王合规',3,1)", orgRoot);
        long orgBiz = db.insert("INSERT INTO sys_org(parent_id,name,code,leader,sort,status) VALUES(?,'业务运营部','BIZ','赵运营',4,1)", orgRoot);
        db.insert("INSERT INTO sys_org(parent_id,name,code,leader,sort,status) VALUES(?,'华东分中心','EAST','钱华东',5,1)", orgRoot);

        // 角色
        long roleAdmin = db.insert("INSERT INTO sys_role(name,code,data_scope,remark,status) VALUES('超级管理员','ADMIN','ALL','拥有全部菜单与数据权限',1)");
        long roleOps = db.insert("INSERT INTO sys_role(name,code,data_scope,remark,status) VALUES('运维管理员','OPS','ORG','负责设备、链路、预览与运维',1)");
        long roleSec = db.insert("INSERT INTO sys_role(name,code,data_scope,remark,status) VALUES('安全审计员','AUDITOR','ALL','负责审计、审批与权限监督',1)");
        long roleView = db.insert("INSERT INTO sys_role(name,code,data_scope,remark,status) VALUES('只读用户','VIEWER','ORG','仅查看，不可导出与配置',1)");

        // 菜单
        String[][] menus = {
                {"工作台", "/dashboard", "dashboard:view", "C", "0", "1"},
                {"核心业务管理", "", "", "M", "0", "2"},
                {"视频接入", "/device/access", "device:view", "C", "2", "21"},
                {"实时传输", "/device/transmit", "transmit:view", "C", "2", "22"},
                {"链路保障", "/device/link", "link:view", "C", "2", "23"},
                {"安全机制", "/security", "security:view", "C", "2", "24"},
                {"远程控制", "/device/control", "ptz:control", "C", "2", "25"},
                {"平台联动", "/linkage", "linkage:view", "C", "2", "26"},
                {"扩展能力", "/extend", "extend:view", "C", "2", "27"},
                {"实时视频与数据管理", "", "", "M", "0", "3"},
                {"实时视频预览", "/preview", "preview:view", "C", "10", "31"},
                {"录像管理", "/record", "record:view", "C", "10", "32"},
                {"图像增强", "/enhance", "enhance:view", "C", "10", "33"},
                {"智能告警", "/alert", "alert:view", "C", "10", "34"},
                {"数据管理", "/data", "data:view", "C", "10", "35"},
                {"系统运维", "/ops", "ops:view", "C", "10", "36"},
                {"接口服务", "/openapi", "openapi:view", "C", "10", "37"},
                {"用户管理", "", "", "M", "0", "4"},
                {"用户权限管理", "/user", "user:view", "C", "18", "41"},
                {"用户中心设置", "/profile", "profile:view", "C", "18", "42"}
        };
        Map<String, Long> menuIds = new HashMap<>();
        Map<String, Long> menuIdByName = new HashMap<>();
        for (String[] m : menus) {
            long pid = "0".equals(m[4]) ? 0 : menuIdByName.getOrDefault("__idx_" + m[4], 0L);
            long id = db.insert("INSERT INTO sys_menu(parent_id,name,path,perms,menu_type,sort) VALUES(?,?,?,?,?,?)",
                    pid, m[0], m[1], m[2], m[3], Integer.parseInt(m[5]));
            menuIdByName.put("__idx_" + m[5], id);
            menuIdByName.put(m[0], id);
            menuIds.put(m[0], id);
        }
        List<Long> allMenuIds = new ArrayList<>(menuIds.values());
        for (long mid : allMenuIds) db.insertNoKey("INSERT INTO sys_role_menu(role_id,menu_id) VALUES(?,?)", roleAdmin, mid);
        String[] opsMenus = {"工作台", "核心业务管理", "视频接入", "实时传输", "链路保障", "安全机制", "远程控制", "平台联动", "扩展能力", "实时视频与数据管理", "实时视频预览", "录像管理", "图像增强", "智能告警", "数据管理", "系统运维", "用户管理", "用户权限管理", "用户中心设置"};
        for (String name : opsMenus) db.insertNoKey("INSERT INTO sys_role_menu(role_id,menu_id) VALUES(?,?)", roleOps, menuIds.get(name));
        String[] secMenus = {"工作台", "核心业务管理", "安全机制", "平台联动", "实时视频与数据管理", "录像管理", "智能告警", "数据管理", "系统运维", "接口服务", "用户管理", "用户权限管理", "用户中心设置"};
        for (String name : secMenus) db.insertNoKey("INSERT INTO sys_role_menu(role_id,menu_id) VALUES(?,?)", roleSec, menuIds.get(name));
        String[] viewMenus = {"工作台", "核心业务管理", "实时传输", "实时视频与数据管理", "实时视频预览", "录像管理", "智能告警", "数据管理", "用户管理", "用户中心设置"};
        for (String name : viewMenus) db.insertNoKey("INSERT INTO sys_role_menu(role_id,menu_id) VALUES(?,?)", roleView, menuIds.get(name));
        db.insertNoKey("INSERT INTO sys_role_org(role_id,org_id) VALUES(?,?)", roleOps, orgOps);
        db.insertNoKey("INSERT INTO sys_role_org(role_id,org_id) VALUES(?,?)", roleView, orgBiz);

        // 用户（演示账号口令均为文档约定的强口令）
        db.insert("INSERT INTO sys_user(username,password_hash,nickname,org_id,role_id,phone,email,status,pwd_updated_at) VALUES(?,?,?,?,?,?,?,1,?)",
                "admin", "$2b$10$uv65CJmmLJwea8MshJsit..5LnuYHymscK7lwQvIaevqT90Px1Qm2", "系统管理员", orgRoot, roleAdmin, "13800000001", "admin@video.local", now);
        db.insert("INSERT INTO sys_user(username,password_hash,nickname,org_id,role_id,phone,email,status,pwd_updated_at) VALUES(?,?,?,?,?,?,?,1,?)",
                "operator", "$2b$10$ibfDyQhQVmOqaV57olFUXe7dIGkVmXYVKBTYZGc/Lf1CwWaXaw52a", "李运维", orgOps, roleOps, "13800000002", "operator@video.local", now);
        db.insert("INSERT INTO sys_user(username,password_hash,nickname,org_id,role_id,phone,email,status,pwd_updated_at) VALUES(?,?,?,?,?,?,?,1,?)",
                "auditor", "$2b$10$Y0jQwiLLt.DpwjTMDyMdU.u8DxuyPxPVAMtEkgqHv54bLBlpLA6Zq", "王合规", orgSec, roleSec, "13800000003", "auditor@video.local", now);
        db.insert("INSERT INTO sys_user(username,password_hash,nickname,org_id,role_id,phone,email,status,pwd_updated_at) VALUES(?,?,?,?,?,?,?,1,?)",
                "viewer", "$2b$10$au7CglFqKiRSMEhu/gZZmO.CccygLvywj/HVK/35T6VQDFrpLBjjm", "赵只读", orgBiz, roleView, "13800000004", "viewer@video.local", now);
        db.insert("INSERT INTO sys_user(username,password_hash,nickname,org_id,role_id,phone,email,status,pwd_updated_at) VALUES(?,?,?,?,?,?,?,1,?)",
                "chenwei", "$2b$10$au7CglFqKiRSMEhu/gZZmO.CccygLvywj/HVK/35T6VQDFrpLBjjm", "陈伟", orgOps, roleOps, "13800000005", "chenwei@video.local", now);

        // 登录策略
        db.insert("INSERT INTO sys_login_policy(min_length,require_complex,max_retry,lock_minutes,session_timeout,audit_retention_days) VALUES(8,1,5,15,30,180)");

        // 系统配置
        db.insert("INSERT INTO sys_config(cfg_key,cfg_value,remark) VALUES('crypto.tls_enabled','true','视频流与接口调用采用 TLS 1.2+ 加密通道')");
        db.insert("INSERT INTO sys_config(cfg_key,cfg_value,remark) VALUES('crypto.stream_encrypt','true','视频流传输加密')");
        db.insert("INSERT INTO sys_config(cfg_key,cfg_value,remark) VALUES('export.approval_enabled','true','敏感数据导出进入审批流程')");
        db.insert("INSERT INTO sys_config(cfg_key,cfg_value,remark) VALUES('export.log_keep','true','导出操作完整留痕')");
        db.insert("INSERT INTO sys_config(cfg_key,cfg_value,remark) VALUES('raw.stream_preserve','true','原始视频只读留存，增强仅作用于副本')");
        db.insert("INSERT INTO sys_config(cfg_key,cfg_value,remark) VALUES('ops.backup_cron','0 2 * * *','每日凌晨 2 点自动备份配置')");
        db.insert("INSERT INTO sys_config(cfg_key,cfg_value,remark) VALUES('ops.log_retention_days','180','审计日志保留不少于 180 天')");
        db.insert("INSERT INTO sys_config(cfg_key,cfg_value,remark) VALUES('ops.weak_password_check','true','禁止弱口令')");
        db.insert("INSERT INTO sys_config(cfg_key,cfg_value,remark) VALUES('extend.point_template','标准点位接入模板','新增点位快速纳入分组与策略')");
        db.insert("INSERT INTO sys_config(cfg_key,cfg_value,remark) VALUES('extend.role_template','角色权限模板','按组织/岗位/业务场景配置')");
        db.insert("INSERT INTO sys_config(cfg_key,cfg_value,remark) VALUES('extend.storage_template','存储扩容模板','按容量与周期扩展')");
        db.insert("INSERT INTO sys_config(cfg_key,cfg_value,remark) VALUES('api.doc_base','/api/open','开放接口基础路径')");
        db.insert("INSERT INTO sys_config(cfg_key,cfg_value,remark) VALUES('api.rate_limit','60','默认每分钟限流次数')");

        // 设备分组
        long g1 = db.insert("INSERT INTO device_group(name,parent_id,remark) VALUES('园区周界',0,'周界防护点位')");
        long g2 = db.insert("INSERT INTO device_group(name,parent_id,remark) VALUES('厂区道路',0,'道路与卡口点位')");
        long g3 = db.insert("INSERT INTO device_group(name,parent_id,remark) VALUES('生产车间',0,'车间重点区域')");
        long g4 = db.insert("INSERT INTO device_group(name,parent_id,remark) VALUES('仓储区域',0,'仓库与装卸区')");
        long g5 = db.insert("INSERT INTO device_group(name,parent_id,remark) VALUES('办公楼宇',0,'大厅与楼道')");

        // 设备（24 台，多协议）
        Object[][] devices = {
                {"CAM-001", "东门周界枪机", "GB28181", g1, "10.20.1.11", 5060, "34020000001320000001", "海康威视", "DS-2CD3T46", "ONLINE", 99.6, 2048, 512},
                {"CAM-002", "西门周界枪机", "GB28181", g1, "10.20.1.12", 5060, "34020000001320000002", "海康威视", "DS-2CD3T46", "ONLINE", 99.2, 2048, 512},
                {"CAM-003", "北门周界球机", "ONVIF", g1, "10.20.1.13", 80, "", "大华", "DH-SD6C", "ONLINE", 98.8, 4096, 768},
                {"CAM-004", "南门周界枪机", "RTSP", g1, "10.20.1.14", 554, "", "宇视", "IPC2122", "OFFLINE", 92.4, 2048, 512},
                {"CAM-005", "主干道卡口1", "GB28181", g2, "10.20.2.21", 5060, "34020000001320000005", "海康威视", "iDS-2CD7A", "ONLINE", 99.9, 4096, 1024},
                {"CAM-006", "主干道卡口2", "GB28181", g2, "10.20.2.22", 5060, "34020000001320000006", "海康威视", "iDS-2CD7A", "ONLINE", 99.4, 4096, 1024},
                {"CAM-007", "货运通道", "RTSP", g2, "10.20.2.23", 554, "", "大华", "DH-IPC-HFW", "ONLINE", 98.1, 2048, 512},
                {"CAM-008", "停车场入口", "ONVIF", g2, "10.20.2.24", 80, "", "宇视", "IPC-B2", "ONLINE", 97.5, 2048, 512},
                {"CAM-009", "一号车间东", "GB28181", g3, "10.20.3.31", 5060, "34020000001320000009", "海康威视", "DS-2CD2T", "ONLINE", 99.8, 2048, 512},
                {"CAM-010", "一号车间西", "GB28181", g3, "10.20.3.32", 5060, "34020000001320000010", "海康威视", "DS-2CD2T", "ONLINE", 99.5, 2048, 512},
                {"CAM-011", "二号车间球机", "ONVIF", g3, "10.20.3.33", 80, "", "大华", "DH-SD6C", "ALARM", 95.2, 4096, 768},
                {"CAM-012", "车间通道", "RTSP", g3, "10.20.3.34", 554, "", "宇视", "IPC2122", "ONLINE", 99.1, 2048, 512},
                {"CAM-013", "一号仓库", "GB28181", g4, "10.20.4.41", 5060, "34020000001320000013", "海康威视", "DS-2CD3T", "ONLINE", 99.3, 2048, 512},
                {"CAM-014", "二号仓库", "GB28181", g4, "10.20.4.42", 5060, "34020000001320000014", "海康威视", "DS-2CD3T", "ONLINE", 98.9, 2048, 512},
                {"CAM-015", "装卸平台", "ONVIF", g4, "10.20.4.43", 80, "", "大华", "DH-IPC-HFW", "OFFLINE", 90.8, 2048, 512},
                {"CAM-016", "仓库消防通道", "RTSP", g4, "10.20.4.44", 554, "", "宇视", "IPC2122", "ONLINE", 99.0, 2048, 512},
                {"CAM-017", "办公楼大厅", "GB28181", g5, "10.20.5.51", 5060, "34020000001320000017", "海康威视", "DS-2CD2T", "ONLINE", 99.7, 2048, 512},
                {"CAM-018", "办公楼电梯厅", "ONVIF", g5, "10.20.5.52", 80, "", "大华", "DH-IPC-HDBW", "ONLINE", 99.4, 2048, 512},
                {"CAM-019", "办公楼东楼道", "RTSP", g5, "10.20.5.53", 554, "", "宇视", "IPC2122", "ONLINE", 98.6, 2048, 512},
                {"CAM-020", "办公楼西楼道", "RTSP", g5, "10.20.5.54", 554, "", "宇视", "IPC2122", "ALARM", 96.1, 2048, 512},
                {"CAM-021", "危化品库房", "GB28181", g3, "10.20.3.35", 5060, "34020000001320000021", "海康威视", "DS-2CD3T", "ONLINE", 99.9, 4096, 1024},
                {"CAM-022", "甲供协议门禁点位", "CUSTOM", g1, "10.20.1.15", 9000, "", "甲方自研", "GW-100", "ONLINE", 97.2, 2048, 512},
                {"CAM-023", "厂区制高点", "ONVIF", g2, "10.20.2.25", 80, "", "大华", "DH-SD6C", "ONLINE", 99.1, 4096, 1024},
                {"CAM-024", "变电站周界", "GB28181", g3, "10.20.3.36", 5060, "34020000001320000024", "海康威视", "DS-2CD3T", "ONLINE", 99.5, 2048, 512}
        };
        List<Long> deviceIds = new ArrayList<>();
        for (Object[] d : devices) {
            String ip = (String) d[4];
            String sub = (String) d[0];
            long id = db.insert("INSERT INTO device(code,name,protocol,group_id,org_id,ip,port,channel_no,stream_url,sub_stream_url,manufacturer,model,status,online_rate,main_bitrate,sub_bitrate,last_heartbeat,ptz_support,record_enabled,remark) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    d[0], d[1], d[2], d[3], orgOps, ip, d[5], d[6],
                    "rtsp://" + ip + ":554/Streaming/Channels/101", "rtsp://" + ip + ":554/Streaming/Channels/102",
                    d[7], d[8], d[9], d[10], d[11], d[12],
                    "OFFLINE".equals(d[9]) ? now.minusMinutes(35) : now.minusSeconds(new Random().nextInt(20)),
                    "ONLINE".equals(d[9]) || "ALARM".equals(d[9]) ? 1 : 0, 1,
                    "OFFLINE".equals(d[9]) ? "设备离线，等待链路恢复" : "");
            deviceIds.add(id);
        }

        // 链路质量（每台设备 8 个采样点）
        Random rnd = new Random(42);
        for (Long did : deviceIds) {
            Map<String, Object> dev = db.one("SELECT status FROM device WHERE id=?", did);
            boolean offline = "OFFLINE".equals(dev.get("status"));
            for (int i = 7; i >= 0; i--) {
                int loss = offline ? 8 + rnd.nextInt(10) : rnd.nextInt(3);
                int latency = offline ? 220 + rnd.nextInt(120) : 18 + rnd.nextInt(45);
                int jitter = offline ? 40 + rnd.nextInt(40) : 2 + rnd.nextInt(10);
                int score = Math.max(35, 100 - loss * 6 - jitter - latency / 10);
                db.insert("INSERT INTO link_quality(device_id,packet_loss,latency_ms,jitter_ms,bitrate_kbps,fps,quality_score,edge_cache_mb,reconnect_count,resend_pending,sampled_at) VALUES(?,?,?,?,?,?,?,?,?,?,?)",
                        did, loss, latency, jitter, offline ? 0 : 1800 + rnd.nextInt(2400), offline ? 0 : 25,
                        score, offline ? 120 + rnd.nextInt(300) : rnd.nextInt(30), offline ? 3 : 0, offline ? 2 : 0,
                        now.minusMinutes(i * 30L));
            }
        }

        // 预置位
        String[] presetNames = {"全景", "大门入口", "通道中段", "重点区域"};
        for (Long did : deviceIds) {
            Map<String, Object> dev = db.one("SELECT ptz_support FROM device WHERE id=?", did);
            if (((Number) dev.get("ptz_support")).intValue() == 1) {
                for (int p = 1; p <= 4; p++) {
                    db.insert("INSERT INTO ptz_preset(device_id,preset_no,name) VALUES(?,?,?)", did, p, presetNames[p - 1]);
                }
            }
        }
        // 云台指令记录
        String[] cmds = {"LEFT", "RIGHT", "UP", "DOWN", "ZOOM_IN", "PRESET_CALL"};
        for (int i = 0; i < 10; i++) {
            db.insert("INSERT INTO ptz_command(device_id,command,param,speed,operator,created_at) VALUES(?,?,?,?,?,?)",
                    deviceIds.get(i), cmds[i % cmds.length], cmds[i % cmds.length], 5, "admin", now.minusMinutes(i * 13L));
        }

        // 录像计划
        db.insert("INSERT INTO record_plan(name,device_group_id,device_id,week_days,start_time,end_time,record_type,retention_days,enabled) VALUES('周界全天连续录像',?,NULL,'1,2,3,4,5,6,7','00:00','23:59','CONTINUOUS',30,1)", g1);
        db.insert("INSERT INTO record_plan(name,device_group_id,device_id,week_days,start_time,end_time,record_type,retention_days,enabled) VALUES('道路卡口全天录像',?,NULL,'1,2,3,4,5,6,7','00:00','23:59','CONTINUOUS',30,1)", g2);
        db.insert("INSERT INTO record_plan(name,device_group_id,device_id,week_days,start_time,end_time,record_type,retention_days,enabled) VALUES('车间工作时段录像',?,NULL,'1,2,3,4,5','08:00','18:00','SCHEDULE',15,1)", g3);
        db.insert("INSERT INTO record_plan(name,device_group_id,device_id,week_days,start_time,end_time,record_type,retention_days,enabled) VALUES('仓储夜间录像',?,NULL,'1,2,3,4,5,6,7','18:00','06:00','SCHEDULE',30,1)", g4);
        db.insert("INSERT INTO record_plan(name,device_group_id,device_id,week_days,start_time,end_time,record_type,retention_days,enabled) VALUES('办公楼事件录像',?,NULL,'1,2,3,4,5','07:00','20:00','EVENT',7,0)", g5);

        // 录像记录
        for (int i = 0; i < 60; i++) {
            long did = deviceIds.get(rnd.nextInt(deviceIds.size()));
            LocalDateTime st = now.minusHours(rnd.nextInt(72)).minusMinutes(rnd.nextInt(50));
            int dur = 300 + rnd.nextInt(3300);
            String type = i % 3 == 0 ? "EVENT" : (i % 3 == 1 ? "SCHEDULE" : "CONTINUOUS");
            db.insert("INSERT INTO recording(device_id,file_name,start_time,end_time,duration_sec,size_mb,record_type,storage_path,status) VALUES(?,?,?,?,?,?,?,?,?)",
                    did, "REC_" + did + "_" + st.toString().replace("-", "").replace(":", "").replace("T", "_").substring(0, 13) + ".mp4",
                    st, st.plusSeconds(dur), dur, Math.max(12, dur / 8), type, "/data/video-platform/recordings/", "READY");
        }

        // 图像增强算法（9 种）
        String[][] algos = {
                {"LOW_LIGHT", "低照度增强", "提升暗光环境画面亮度与可用性"},
                {"DENOISE", "噪声抑制", "抑制低照度下的画面噪点"},
                {"CONTRAST", "对比度增强", "增强画面明暗对比"},
                {"DETAIL", "局部细节增强", "强化目标边缘与局部纹理"},
                {"EIS", "电子防抖", "抑制风载与振动造成的画面抖动"},
                {"DEHAZE", "雾霾抑制", "改善雨雾天气下的画面通透度"},
                {"OVEREXPOSE", "过曝抑制", "抑制强光区域过曝"},
                {"SHADOW", "暗部提升", "提升阴影区域细节"},
                {"CONTOUR", "目标轮廓增强", "增强目标轮廓便于识别"}
        };
        for (int i = 0; i < algos.length; i++) {
            db.insert("INSERT INTO enhance_algo(code,name,description,enabled,apply_scope,sort) VALUES(?,?,?,?,?,?)",
                    algos[i][0], algos[i][1], algos[i][2], i < 3 ? 1 : 0, "DISPLAY_COPY", i + 1);
        }
        // 增强配置示例
        db.insert("INSERT INTO enhance_config(algo_id,device_id,time_range,scene,enabled) VALUES(1,?,?,?,1)", deviceIds.get(3), "NIGHT", "LOW_LIGHT");
        db.insert("INSERT INTO enhance_config(algo_id,device_id,time_range,scene,enabled) VALUES(2,?,?,?,1)", deviceIds.get(10), "NIGHT", "LOW_LIGHT");
        db.insert("INSERT INTO enhance_config(algo_id,device_id,time_range,scene,enabled) VALUES(3,?,?,?,1)", deviceIds.get(14), "ALL_DAY", "FOG");
        db.insert("INSERT INTO enhance_config(algo_id,device_id,time_range,scene,enabled) VALUES(4,?,?,?,1)", deviceIds.get(20), "ALL_DAY", "ALL");
        db.insert("INSERT INTO enhance_config(algo_id,device_id,time_range,scene,enabled) VALUES(5,?,?,?,1)", deviceIds.get(22), "ALL_DAY", "WIND");

        // 告警规则
        String[][] rules = {
                {"周界区域入侵检测", "INTRUSION", "1", "HIGH", "0.65", "yolov8n"},
                {"周界越界检测", "CROSS_LINE", "2", "HIGH", "0.60", "yolov8n"},
                {"道路人员车辆检测", "PERSON_VEHICLE", "5", "MEDIUM", "0.70", "yolov8n"},
                {"车间人员滞留检测", "LOITER", "9", "MEDIUM", "0.55", "yolov8n"},
                {"镜头遮挡检测", "OCCLUSION", "11", "MEDIUM", "0.50", "yolov8n"},
                {"画面异常检测", "ABNORMAL", "12", "LOW", "0.45", "yolov8n"},
                {"设备离线告警", "OFFLINE", "4", "HIGH", "0.00", "system"},
                {"仓库烟火检测", "SMOKE", "13", "HIGH", "0.60", "yolov8s"}
        };
        List<Long> ruleIds = new ArrayList<>();
        for (String[] r : rules) {
            ruleIds.add(db.insert("INSERT INTO alert_rule(name,alert_type,device_id,region_json,threshold,level,model_name,enabled) VALUES(?,?,?,?,?,?,?,1)",
                    r[0], r[1], deviceIds.get(Integer.parseInt(r[2]) - 1), "[[0.1,0.1],[0.9,0.1],[0.9,0.9],[0.1,0.9]]",
                    Double.parseDouble(r[4]), r[3], r[5]));
        }

        // 告警事件（50 条）
        String[] types = {"INTRUSION", "CROSS_LINE", "PERSON_VEHICLE", "LOITER", "OCCLUSION", "ABNORMAL", "OFFLINE", "SMOKE"};
        String[] typeNames = {"区域入侵", "越界检测", "人员/车辆检测", "人员滞留", "镜头遮挡", "画面异常", "设备离线", "烟火检测"};
        String[] levels = {"HIGH", "HIGH", "MEDIUM", "MEDIUM", "MEDIUM", "LOW", "HIGH", "HIGH"};
        String[] statuses = {"PENDING", "HANDLING", "HANDLED", "CLOSED"};
        List<Long> eventIds = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            int t = rnd.nextInt(types.length);
            int di = rnd.nextInt(deviceIds.size());
            LocalDateTime at = now.minusHours(rnd.nextInt(120)).minusMinutes(rnd.nextInt(50));
            String status = statuses[rnd.nextInt(statuses.length)];
            String handler = "PENDING".equals(status) ? null : (rnd.nextBoolean() ? "admin" : "operator");
            long eid = db.insert("INSERT INTO alert_event(alert_no,alert_type,level,device_id,rule_id,title,description,snapshot_path,status,handler,handle_remark,occurred_at,handled_at,pushed) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    "ALT-" + (20261229000L + i), types[t], levels[t], deviceIds.get(di), ruleIds.get(t),
                    typeNames[t] + " - " + db.one("SELECT name FROM device WHERE id=?", deviceIds.get(di)).get("name"),
                    "检测到" + typeNames[t] + "，置信度 " + (0.6 + rnd.nextInt(35) / 100.0) + "，关联点位 " + db.one("SELECT name FROM device WHERE id=?", deviceIds.get(di)).get("name"),
                    "/data/video-platform/snapshots/alert_" + (20261229000L + i) + ".jpg", status, handler,
                    "PENDING".equals(status) ? null : "已核实并处置",
                    at, "PENDING".equals(status) ? null : at.plusMinutes(15 + rnd.nextInt(60)), rnd.nextBoolean() ? 1 : 0);
            eventIds.add(eid);
            if (!"PENDING".equals(status)) {
                db.insert("INSERT INTO alert_dispose_log(event_id,action,operator,remark,created_at) VALUES(?,?,?,?,?)", eid, "HANDLE", handler, "已核实并处置", at.plusMinutes(20));
            }
        }
        // 今日告警补充
        for (int i = 0; i < 6; i++) {
            int t = rnd.nextInt(types.length);
            int di = rnd.nextInt(deviceIds.size());
            long eid = db.insert("INSERT INTO alert_event(alert_no,alert_type,level,device_id,rule_id,title,description,snapshot_path,status,occurred_at,pushed) VALUES(?,?,?,?,?,?,?,?,?,?,0)",
                    "ALT-" + (20261229500L + i), types[t], levels[t], deviceIds.get(di), ruleIds.get(t),
                    typeNames[t] + " - " + db.one("SELECT name FROM device WHERE id=?", deviceIds.get(di)).get("name"),
                    "今日实时检测到" + typeNames[t] + "，待确认处置", "/data/video-platform/snapshots/alert_today_" + i + ".jpg", "PENDING",
                    now.minusMinutes(10 + i * 23L));
            eventIds.add(eid);
        }

        // 联动平台
        long p1 = db.insert("INSERT INTO platform_link(name,endpoint,link_type,event_types,status,last_push_at,push_count,fail_count,remark) VALUES('集团应急指挥平台','https://emergency.example.internal/api/alert/push','WEBHOOK','INTRUSION,CROSS_LINE,OFFLINE','CONNECTED',?,128,2,'告警事件推送')", now.minusMinutes(8));
        long p2 = db.insert("INSERT INTO platform_link(name,endpoint,link_type,event_types,status,last_push_at,push_count,fail_count,remark) VALUES('园区综治中心','https://szzx.example.internal/open/alarm','HTTP','ALL','CONNECTED',?,86,0,'全类型告警推送')", now.minusMinutes(21));
        long p3 = db.insert("INSERT INTO platform_link(name,endpoint,link_type,event_types,status,last_push_at,push_count,fail_count,remark) VALUES('运维工单系统','https://itsm.example.internal/hook/video','WEBHOOK','OFFLINE,ABNORMAL','CONNECTED',?,45,3,'设备异常联动')", now.minusHours(2));
        long p4 = db.insert("INSERT INTO platform_link(name,endpoint,link_type,event_types,status,last_push_at,push_count,fail_count,remark) VALUES('第三方安防平台','https://third.example.internal/callback','WEBHOOK','ALL','DISCONNECTED',?,12,9,'待恢复')", now.minusDays(1));
        for (int i = 0; i < 15; i++) {
            long[] pl = {p1, p2, p3};
            db.insert("INSERT INTO link_push_log(link_id,event_id,status,response_ms,detail,created_at) VALUES(?,?,?,?,?,?)",
                    pl[i % 3], eventIds.get(i), i % 7 == 0 ? "FAIL" : "SUCCESS", 60 + rnd.nextInt(180),
                    i % 7 == 0 ? "目标平台超时" : "推送成功", now.minusMinutes(i * 17L));
        }

        // 接口接入方
        db.insert("INSERT INTO api_client(name,app_key,app_secret,scopes,rate_limit,status,last_call_at) VALUES('集团视频中台','ak_demo_platform_01','sk_demo_secret_platform_01','stream,alert,device,user',120,1,?)", now.minusMinutes(5));
        db.insert("INSERT INTO api_client(name,app_key,app_secret,scopes,rate_limit,status,last_call_at) VALUES('第三方运维系统','ak_demo_ops_02','sk_demo_secret_ops_02','device,alert',60,1,?)", now.minusMinutes(18));
        db.insert("INSERT INTO api_client(name,app_key,app_secret,scopes,rate_limit,status,last_call_at) VALUES('测试接入方','ak_demo_test_03','sk_demo_secret_test_03','stream',30,0,?)", now.minusDays(2));
        String[] apis = {"视频流接口", "告警接口", "设备状态接口", "用户权限接口"};
        for (int i = 0; i < 24; i++) {
            db.insert("INSERT INTO api_call_log(app_key,api_name,method,status_code,cost_ms,ip,created_at) VALUES(?,?,?,?,?,?,?)",
                    i % 3 == 0 ? "ak_demo_platform_01" : "ak_demo_ops_02", apis[i % 4], "GET", i % 11 == 0 ? 401 : 200,
                    20 + rnd.nextInt(150), "10.20.8." + (10 + i % 20), now.minusMinutes(i * 11L));
        }

        // 存储节点
        db.insert("INSERT INTO storage_node(name,node_type,total_tb,used_tb,status,path) VALUES('中心存储节点-01','CENTER',200.00,86.40,'ONLINE','/data/video-platform/storage/center01')");
        db.insert("INSERT INTO storage_node(name,node_type,total_tb,used_tb,status,path) VALUES('中心存储节点-02','CENTER',200.00,41.20,'ONLINE','/data/video-platform/storage/center02')");
        db.insert("INSERT INTO storage_node(name,node_type,total_tb,used_tb,status,path) VALUES('边缘缓存节点-东区','EDGE',32.00,11.80,'ONLINE','/data/video-platform/storage/edge-east')");
        db.insert("INSERT INTO storage_node(name,node_type,total_tb,used_tb,status,path) VALUES('边缘缓存节点-西区','EDGE',32.00,27.60,'WARN','/data/video-platform/storage/edge-west')");

        // 服务状态
        String[][] svcs = {
                {"平台应用服务", "video-platform-app", "UP", "12.5", "38.2", "720"},
                {"流媒体转发服务", "zlm-media", "UP", "18.3", "42.1", "720"},
                {"协议适配网关", "protocol-gateway", "UP", "9.6", "21.4", "720"},
                {"智能分析服务", "ai-analyzer", "UP", "46.8", "58.7", "720"},
                {"图像增强服务", "enhance-engine", "UP", "32.4", "44.2", "720"},
                {"消息推送服务", "message-push", "UP", "5.2", "12.8", "720"}
        };
        for (String[] s : svcs) {
            db.insert("INSERT INTO service_status(name,code,status,cpu_percent,mem_percent,uptime_hours,version) VALUES(?,?,?,?,?,?,?)",
                    s[0], s[1], s[2], Double.parseDouble(s[3]), Double.parseDouble(s[4]), Integer.parseInt(s[5]), "1.0.0");
        }

        // 数据标签
        String[][] tags = {
                {"重点事件", "#DC2626", "18"}, {"待复核", "#F59E0B", "9"}, {"已归档", "#2563EB", "26"},
                {"周界", "#0EA5E9", "14"}, {"车间", "#10B981", "11"}, {"夜间", "#6366F1", "7"}, {"已推送", "#8B5CF6", "12"}
        };
        for (String[] t : tags) db.insert("INSERT INTO data_tag(name,color,ref_count) VALUES(?,?,?)", t[0], t[1], Integer.parseInt(t[2]));

        // 事件归档
        for (int i = 0; i < 12; i++) {
            db.insert("INSERT INTO event_archive(event_id,archive_no,title,tags,device_id,storage_path,status,archived_by,archived_at) VALUES(?,?,?,?,?,?,?,?,?)",
                    eventIds.get(i), "ARC-20261229-" + String.format("%03d", i + 1),
                    "事件归档-" + typeNames[i % typeNames.length], i % 2 == 0 ? "重点事件,周界" : "已归档,夜间",
                    deviceIds.get(i % deviceIds.size()), "/data/video-platform/archive/arc_" + (i + 1) + "/", "ARCHIVED",
                    i % 2 == 0 ? "admin" : "auditor", now.minusHours(i * 5L));
        }

        // 备份记录
        db.insert("INSERT INTO sys_backup(name,backup_type,size_kb,path,status,operator,created_at) VALUES(?,?,?,?,?,?,?)", "backup-config-20261229", "CONFIG", 2840, "/data/video-platform/backup/backup-config-20261229.tar.gz", "SUCCESS", "admin", now.minusHours(3));
        db.insert("INSERT INTO sys_backup(name,backup_type,size_kb,path,status,operator,created_at) VALUES(?,?,?,?,?,?,?)", "backup-data-20261228", "DATA", 86520, "/data/video-platform/backup/backup-data-20261228.tar.gz", "SUCCESS", "admin", now.minusDays(1));
        db.insert("INSERT INTO sys_backup(name,backup_type,size_kb,path,status,operator,created_at) VALUES(?,?,?,?,?,?,?)", "backup-config-20261228", "CONFIG", 2790, "/data/video-platform/backup/backup-config-20261228.tar.gz", "SUCCESS", "operator", now.minusDays(1));
        db.insert("INSERT INTO sys_backup(name,backup_type,size_kb,path,status,operator,created_at) VALUES(?,?,?,?,?,?,?)", "backup-data-20261227", "DATA", 84210, "/data/video-platform/backup/backup-data-20261227.tar.gz", "FAILED", "operator", now.minusDays(2));

        // 导出审批
        db.insert("INSERT INTO sys_export_approval(title,export_type,biz_id,applicant_id,applicant,reason,scope,status,approver,approve_remark,created_at,approved_at) VALUES('录像片段导出-周界事件取证','RECORD',1,2,'operator','事件取证需要','点位 CAM-001 2026-12-29 08:00-08:15','PENDING',NULL,NULL,?,NULL)", now.minusHours(2));
        db.insert("INSERT INTO sys_export_approval(title,export_type,biz_id,applicant_id,applicant,reason,scope,status,approver,approve_remark,created_at,approved_at) VALUES('告警数据导出-近7日统计','DATA',NULL,4,'viewer','月度安全分析','近 7 日全部告警事件','PENDING',NULL,NULL,?,NULL)", now.minusHours(5));
        db.insert("INSERT INTO sys_export_approval(title,export_type,biz_id,applicant_id,applicant,reason,scope,status,approver,approve_remark,created_at,approved_at) VALUES('截图取证导出-区域入侵','SNAPSHOT',NULL,2,'operator','告警处置留档','点位 CAM-005 抓拍图 3 张','APPROVED','auditor','同意导出',?,?)", now.minusDays(1), now.minusHours(20));
        db.insert("INSERT INTO sys_export_approval(title,export_type,biz_id,applicant_id,applicant,reason,scope,status,approver,approve_remark,created_at,approved_at) VALUES('录像片段导出-车间异常','RECORD',5,2,'operator','原因不明','点位 CAM-011 2026-12-28 14:00-15:00','REJECTED','auditor','导出范围需补充审批说明',?,?)", now.minusDays(2), now.minusDays(2));
        db.insert("INSERT INTO sys_export_approval(title,export_type,biz_id,applicant_id,applicant,reason,scope,status,approver,approve_remark,created_at,approved_at) VALUES('数据备份导出-归档事件','DATA',NULL,4,'viewer','季度归档','归档事件 12 条','APPROVED','admin','同意',?,?)", now.minusDays(3), now.minusDays(3));

        // 通知
        db.insert("INSERT INTO sys_notice(title,content,notice_type,status,created_at) VALUES('系统运行状态正常','全部服务运行正常，链路质量良好','SYSTEM','UNREAD',?)", now.minusMinutes(12));
        db.insert("INSERT INTO sys_notice(title,content,notice_type,status,created_at) VALUES('边缘缓存节点-西区存储告警','存储使用率超过 85%，建议扩容','STORAGE','UNREAD',?)", now.minusMinutes(45));
        db.insert("INSERT INTO sys_notice(title,content,notice_type,status,created_at) VALUES('待处理导出审批 2 条','请安全审计员及时处理导出审批','APPROVAL','UNREAD',?)", now.minusHours(2));
        db.insert("INSERT INTO sys_notice(title,content,notice_type,status,created_at) VALUES('设备离线告警','点位 CAM-004 南门周界枪机 已离线','DEVICE','READ',?)", now.minusHours(3));
        db.insert("INSERT INTO sys_notice(title,content,notice_type,status,created_at) VALUES('今日告警统计','今日新增告警 6 条，待处置 6 条','ALERT','READ',?)", now.minusHours(5));

        // 审计日志
        Object[][] logs = {
                {"安全机制", "登录", "admin", "登录成功", "SUCCESS", 0},
                {"视频接入", "新增设备", "东门周界枪机", "编码 CAM-001", "SUCCESS", 3},
                {"远程控制", "云台控制", "东门周界枪机", "PRESET_CALL 全景 速度5", "SUCCESS", 5},
                {"智能告警", "处置告警", "ALT-20261229001", "HANDLE 已核实并处置", "SUCCESS", 8},
                {"安全机制", "审批通过", "截图取证导出-区域入侵", "同意导出", "SUCCESS", 12},
                {"安全机制", "登录", "operator", "登录成功", "SUCCESS", 18},
                {"系统运维", "修改系统参数", "ops.log_retention_days", "值 180", "SUCCESS", 22},
                {"链路保障", "手动重连", "4", "触发断链重连", "SUCCESS", 27},
                {"图像增强", "算法启停", "低照度增强", "启用", "SUCCESS", 33},
                {"平台联动", "告警推送", "ALT-20261229003", "推送至 3 个平台", "SUCCESS", 41},
                {"数据管理", "事件归档", "事件归档-区域入侵", "归档编号 1", "SUCCESS", 48},
                {"安全机制", "登录", "viewer", "密码错误", "FAIL", 55},
                {"录像管理", "申请片段导出", "REC_CAM-001.mp4", "进入审批流程", "SUCCESS", 61},
                {"用户权限管理", "配置菜单权限", "2", "菜单数 19", "SUCCESS", 70},
                {"接口服务", "新增接入方", "集团视频中台", "生成接口凭证", "SUCCESS", 78}
        };
        for (Object[] l : logs) {
            db.update("INSERT INTO sys_audit_log(user_id,username,module,action,target,detail,ip,result,created_at) VALUES(?,?,?,?,?,?,?,?,?)",
                    l[0].equals("登录") ? 1 : 1, l[0].equals("安全机制") ? "admin" : "admin", l[0], l[1], l[2], l[3], "10.20.0.21", l[4],
                    now.minusMinutes(((Number) l[5]).longValue()));
        }
        db.update("INSERT INTO sys_audit_log(user_id,username,module,action,target,detail,ip,result,created_at) VALUES(4,'viewer','安全机制','登录','viewer','密码错误','10.20.0.35','FAIL',?)", now.minusMinutes(55));

        // 采集会话
        for (int i = 0; i < 6; i++) {
            db.insert("INSERT INTO stream_session(device_id,stream_type,protocol,url,viewer,status,started_at,ended_at) VALUES(?,?,?,?,?,?,?,?)",
                    deviceIds.get(i), i % 2 == 0 ? "MAIN" : "SUB", "WEBRTC",
                    "rtsp://10.20.1.1" + (i + 1) + ":554/Streaming/Channels/10" + (i % 2 + 1),
                    i % 2 == 0 ? "admin" : "operator", "ENDED", now.minusHours(i + 1), now.minusHours(i + 1).plusMinutes(25));
        }

        // 抓拍记录
        for (int i = 0; i < 10; i++) {
            db.insert("INSERT INTO snapshot(device_id,event_id,file_name,image_path,source,operator,created_at) VALUES(?,?,?,?,?,?,?)",
                    deviceIds.get(i), eventIds.get(i), "snap_" + (i + 1) + ".jpg", "/data/video-platform/snapshots/snap_" + (i + 1) + ".jpg",
                    "ORIGINAL", i % 2 == 0 ? "admin" : "operator", now.minusHours(i * 2L));
        }
    }
}
