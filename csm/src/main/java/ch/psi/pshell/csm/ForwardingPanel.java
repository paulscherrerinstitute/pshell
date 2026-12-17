package ch.psi.pshell.csm;

import ch.psi.pshell.camserver.CameraClient;
import ch.psi.pshell.camserver.ProxyClient;
import ch.psi.pshell.swing.MonitoredPanel;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import javax.swing.event.TableModelEvent;
import javax.swing.table.DefaultTableModel;

/**
 *
 */
public class ForwardingPanel extends MonitoredPanel {

    final int INSTANCE_COLUMN = 0;
    final int ENABLED_COLUMN = 3;
    ProxyClient proxy;
    final DefaultTableModel model;
    volatile boolean updating = false;
    volatile boolean edited = false;
    final List<Boolean> enabled = new ArrayList<>();    
    
    public ForwardingPanel() {
        initComponents();
        model = (DefaultTableModel) table.getModel();
        table.getModel().addTableModelListener(e -> {
            if (e.getType() == TableModelEvent.UPDATE && e.getColumn() == ENABLED_COLUMN) {
                edited = true;
                updateButtons();
            }
        });    
    }
    
    
    public void setUrl(String url){
        setProxy(new ProxyClient(url));
    }
    
    public String getUrl(){
       if (proxy==null){
           return null;
       }
       return proxy.getUrl();
    }   
    
    public void setProxy(ProxyClient proxy){
        this.proxy = proxy;

    }
    
    public ProxyClient getProxy(){
       return proxy;
    }     
    
    void updateButtons(){
        if (!SwingUtilities.isEventDispatchThread()){
            SwingUtilities.invokeLater(()->{updateButtons();});
            return;
        }        
        buttonApply.setEnabled(!updating && edited && (enabled.size()>0) && changed());
    }
    
    Thread updateTable(){
        enabled.clear();
        var editor = table.getColumnModel().getColumn(ENABLED_COLUMN).getCellEditor();
        if (editor !=null){
            editor.cancelCellEditing();
        }
        Thread t = new Thread(()->{
            try {                
                Map<String, Object> config = proxy.getConfig();
                CameraClient client = new CameraClient(getUrl());   
                Map<String, Map<String, Object>> map = client.getForwarding();
                List<String> cameras = new ArrayList<>(map.keySet());
                Collections.sort(cameras);
                SwingUtilities.invokeLater(()->{                                                
                    model.setNumRows(0);
                    Map<String, String> servers = new HashMap<>();
                    try{
                        for (String server : config.keySet()){
                            List<String> instances =(List<String>) ((Map<String, Object>)(((Map<String, Object>)config).get(server))).getOrDefault("instances", new ArrayList<>());
                            String host = URI.create(server).getHost();                                
                            for (String instance: instances){
                                var instanceName = instance.split(":", 2)[0];
                                servers.put(instanceName, host);
                            }
                        }
                    } catch (Exception ex){
                    }
                    
                    for (String camera: cameras){
                        try{
                            Map forwarding = map.get(camera);
                            int port = (Integer) forwarding.get("forwarder_port");                            
                            boolean enabled = (Boolean) forwarding.getOrDefault("forwarder_enabled",Boolean.TRUE);
                            String server = servers.getOrDefault(camera, "");
                            model.addRow(new Object[]{camera, server, port, enabled });                         
                            this.enabled.add(enabled);
                        } catch (Exception ex){
                            Logger.getLogger(ForwardingPanel.class.getName()).log(Level.WARNING, null, ex);
                        }
                    }
                    updating = false;
                    updateButtons();        
                });
                
            } catch (IOException ex) {
                showException(ex);
            }
        }, "DBP Cameras Update");
        updating = true;
        t.start();
        updateButtons();
        return t;
    }    
        
    @Override
    protected void onShow(){
        updateTable();
    }
    
    
    boolean changed(){
        for (int i=0; i<model.getRowCount(); i++){
            if ((Boolean) model.getValueAt(i, ENABLED_COLUMN)!=enabled.get(i)){             
                return true;
            }
        }
        return false;
    }
    
    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jScrollPane1 = new javax.swing.JScrollPane();
        table = new javax.swing.JTable();
        buttonApply = new javax.swing.JButton();

        table.setAutoCreateRowSorter(true);
        table.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Camera", "Server", "Port", "Enabled"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.String.class, java.lang.String.class, java.lang.Integer.class, java.lang.Boolean.class
            };
            boolean[] canEdit = new boolean [] {
                false, false, false, true
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        table.getTableHeader().setReorderingAllowed(false);
        jScrollPane1.setViewportView(table);

        buttonApply.setText("Apply");
        buttonApply.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                buttonApplyActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
                    .addGroup(layout.createSequentialGroup()
                        .addGap(0, 189, Short.MAX_VALUE)
                        .addComponent(buttonApply)
                        .addGap(0, 190, Short.MAX_VALUE)))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jScrollPane1, javax.swing.GroupLayout.DEFAULT_SIZE, 239, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(buttonApply)
                .addContainerGap())
        );
    }// </editor-fold>//GEN-END:initComponents

    private void buttonApplyActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_buttonApplyActionPerformed
        try{
            updating = true;
            updateButtons();            
            CameraClient client = new CameraClient(getUrl());   
            for (int i=0; i<model.getRowCount(); i++){
                boolean enabled = (Boolean) model.getValueAt(i, ENABLED_COLUMN);
                if (enabled!=this.enabled.get(i)){
                    String camera = (String) model.getValueAt(i, INSTANCE_COLUMN);
                    Logger.getLogger(ForwardingPanel.class.getName()).info("Setting camera " + camera + " forwarding: " + enabled);
                    client.setConfigValue(camera, "forwarder_enabled", enabled );
                }
            }                        
        } catch (Exception ex){
            showException(ex);
        } finally {
            updateTable();            
        }
    }//GEN-LAST:event_buttonApplyActionPerformed


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton buttonApply;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JTable table;
    // End of variables declaration//GEN-END:variables
}
